package fshmn.kerkesat.server.db;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import org.sqlite.SQLiteConfig;

/**
 * Lidhjet me SQLite dhe transaksionet.
 *
 * <p>Një {@link Connection} nuk guxon të përdoret nga dy thread-e njëkohësisht, prandaj mbahen disa lidhje
 * në një {@link BlockingQueue}: thread-i merr një lidhje, e përdor dhe e kthen. Kur janë të gjitha të zëna,
 * thread-i pret te {@code poll}.
 */


//"Klasa Databaza menaxhon lidhjet me databazën SQLite dhe transaksionet.
//  Ajo siguron që disa thread-e të mund ta përdorin databazën pa ndërhyrë te njëri-tjetri."
public class Databaza implements AutoCloseable {

    //Krijohen 8 lidhje me databazën, në mënyrë që disa thread-e të mund të punojnë paralelisht.
    private static final int NUMRI_LIDHJEVE = 8;
    private static final int PRITJA_MAX_MS = 10_000;


    //Mban lidhjet e lira. Një thread merr një lidhje, e përdor dhe pastaj e kthen përsëri në radhë. Nëse të gjitha janë të zëna, thread-i pret.
    private final BlockingQueue<Connection> lidhjet = new ArrayBlockingQueue<>(NUMRI_LIDHJEVE);

    /** Punë me databazën që kthen një rezultat. */
    @FunctionalInterface
    public interface Pune<T> {
        T kryej(Connection lidhja) throws SQLException;
    }

    //Krijon direktoriumin ku ruhet databaza dhe konfiguron SQLite.
    public Databaza(Path skedari) {
        try {
            Path prindi = skedari.toAbsolutePath().getParent();
            Files.createDirectories(prindi);

            SQLiteConfig konfigurimi = new SQLiteConfig();
            konfigurimi.enforceForeignKeys(true);
            konfigurimi.setBusyTimeout(PRITJA_MAX_MS);
            // WAL: lexuesit nuk e presin shkruesin.
            konfigurimi.setJournalMode(SQLiteConfig.JournalMode.WAL);
            // FULL: pas commit-it të dhënat janë në disk 
            konfigurimi.setSynchronous(SQLiteConfig.SynchronousMode.FULL);

            for (int i = 0; i < NUMRI_LIDHJEVE; i++) {
                lidhjet.add(konfigurimi.createConnection("jdbc:sqlite:" + skedari));
            }
            krijoSkemen();
        } catch (SQLException e) {
            throw new GabimDatabaze("Databaza nuk u hap: " + skedari, e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Lexim: të gjitha pyetjet brenda punës e shohin të njëjtën gjendje të databazës (snapshot). */
    public <T> T lexo(Pune<T> puna) {
        return kryej("BEGIN", puna);
    }

    /**
     * Ekzekuton punën si një e tërë: ose ruhen të gjitha ndryshimet (COMMIT), ose asnjëri (ROLLBACK).
     *
     * <p>BEGIN IMMEDIATE e merr të drejtën e shkrimit që në fillim. Kështu, gjendja që lexohet brenda
     * transaksionit nuk mund të ndryshohet nga dikush tjetër para se të shkruajmë ne.
     */
    //Përdoret kur duam të ndryshojmë të dhënat. Nëse gjithçka shkon mirë bëhet COMMIT, nëse ndodh gabim bëhet ROLLBACK.
    public <T> T neTransaksion(Pune<T> puna) {
        return kryej("BEGIN IMMEDIATE", puna);
    }

    private <T> T kryej(String fillimi, Pune<T> puna) {
        Connection lidhja = merrLidhje();
        try {
            ekzekuto(lidhja, fillimi);
            try {
                T rezultati = puna.kryej(lidhja);
                ekzekuto(lidhja, "COMMIT");
                return rezultati;
            } catch (SQLException | RuntimeException e) {
                ekzekuto(lidhja, "ROLLBACK");
                throw e;
            }
        } catch (SQLException e) {
            throw new GabimDatabaze("Transaksioni dështoi", e);
        } finally {
            lidhjet.add(lidhja);
        }
    }

    private static void ekzekuto(Connection lidhja, String sql) throws SQLException {
        try (Statement urdheri = lidhja.createStatement()) {
            urdheri.execute(sql);
        }
    }

    private Connection merrLidhje() {
        try {
            Connection lidhja = lidhjet.poll(PRITJA_MAX_MS, TimeUnit.MILLISECONDS);
            if (lidhja == null) {
                throw new GabimDatabaze("Të gjitha lidhjet me databazën janë të zëna", null);
            }
            return lidhja;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GabimDatabaze("Pritja për lidhje u ndërpre", e);
        }
    }

    private void krijoSkemen() throws IOException {
        String skripti;
        try (InputStream hyrja = Databaza.class.getResourceAsStream("/db/schema.sql")) {
            if (hyrja == null) {
                throw new IOException("Mungon db/schema.sql në classpath");
            }
            skripti = new String(hyrja.readAllBytes(), StandardCharsets.UTF_8);
        }
        neTransaksion(lidhja -> {
            try (Statement urdheri = lidhja.createStatement()) {
                return urdheri.executeUpdate(skripti);
            }
        });
    }

    @Override
    public void close() {
        Connection lidhja;
        while ((lidhja = lidhjet.poll()) != null) {
            try {
                lidhja.close();
            } catch (SQLException e) {
                throw new GabimDatabaze("Lidhja me databazën nuk u mbyll", e);
            }
        }
    }
}
