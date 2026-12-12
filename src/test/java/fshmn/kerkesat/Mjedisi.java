package fshmn.kerkesat;

import fshmn.kerkesat.client.rrjeti.DegjuesiLidhjes;
import fshmn.kerkesat.client.rrjeti.GabimServeri;
import fshmn.kerkesat.client.rrjeti.LidhjaServerit;
import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;
import fshmn.kerkesat.common.modeli.LlojiKerkeses;
import fshmn.kerkesat.common.protokolli.Ngarkesat.KerkeseERe;
import fshmn.kerkesat.common.protokolli.Protokolli;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.common.protokolli.Veprimi;
import fshmn.kerkesat.server.rrjeti.Konfigurimi;
import fshmn.kerkesat.server.rrjeti.Serveri;

import java.io.IOException;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Server i vërtetë në një port të lirë, me databazë të përkohshme, dhe klientë të vërtetë mbi TCP. */
class Mjedisi implements AutoCloseable {

    final Path dosja;
    final Serveri serveri;

    Mjedisi(Path dosja) throws IOException {
        this(new Konfigurimi(0, dosja, 50, Protokolli.KOHA_PA_AKTIVITET_MS));
    }

    Mjedisi(Konfigurimi konfigurimi) throws IOException {
        this.dosja = konfigurimi.dosja();
        this.serveri = new Serveri(konfigurimi);
        serveri.nis();
    }

    Klienti student(int nr) throws Exception {
        return new Klienti("student" + nr, "Student123!");
    }

    Klienti admin(int nr) throws Exception {
        return new Klienti("admin" + nr, "Admin123!");
    }

    Klienti pergjegjes(int nr) throws Exception {
        return new Klienti("pergjegjes" + nr, "Pergjegjes123!");
    }

    /** Pyetje e drejtpërdrejtë në databazë, për të verifikuar atë që është ruajtur vërtet. */
    long numro(String sql) throws SQLException {
        try (Connection lidhja = DriverManager.getConnection("jdbc:sqlite:" + dosja.resolve("kerkesat.db"));
             Statement urdheri = lidhja.createStatement();
             ResultSet r = urdheri.executeQuery(sql)) {
            r.next();
            return r.getLong(1);
        }
    }

    @Override
    public void close() throws IOException {
        serveri.close();
    }

    static KerkeseERe vertetim() {
        return new KerkeseERe(UUID.randomUUID(), LlojiKerkeses.VERTETIM_STUDENTI,
                Map.of("qellimi", "Bursë", "gjuha", "Shqip", "kopje", "2"),
                "Më duhet për aplikim në bursë.", List.of(pdf("leternjoftimi.pdf")));
    }

    static DokumentMePermbajtje pdf(String emri) {
        return new DokumentMePermbajtje(emri, ("%PDF-1.4 përmbajtja e " + emri).getBytes(StandardCharsets.UTF_8));
    }

    /** Klient që pret përgjigjen dhe i mbledh ngjarjet në një radhë. */
    class Klienti implements AutoCloseable, DegjuesiLidhjes {

        final LidhjaServerit lidhja;
        final BlockingQueue<PushEvent> ngjarjet = new LinkedBlockingQueue<>();
        final BlockingQueue<String> gjendjet = new LinkedBlockingQueue<>();

        Klienti(String username, String fjalekalimi) throws IOException, GabimServeri {
            lidhja = new LidhjaServerit("localhost", serveri.porti(), username, fjalekalimi);
            lidhja.nis(this);
        }

        @SuppressWarnings("unchecked")
        <T> T kerko(Veprimi veprimi, Serializable teDhenat) throws Exception {
            try {
                return (T) lidhja.dergo(veprimi, teDhenat).get(30, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                throw e.getCause() instanceof Exception shkaku ? shkaku : e;
            }
        }

        /** Pret ngjarjen e parë të këtij lloji; kthen null nëse nuk vjen brenda 5 sekondave. */
        @SuppressWarnings("unchecked")
        <T> T prit(PushEvent.Lloji lloji) throws InterruptedException {
            PushEvent ngjarja;
            while ((ngjarja = ngjarjet.poll(5, TimeUnit.SECONDS)) != null) {
                if (ngjarja.lloji() == lloji) {
                    return (T) ngjarja.teDhenat();
                }
            }
            return null;
        }

        @Override
        public void ngjarje(PushEvent ngjarja) {
            ngjarjet.add(ngjarja);
        }

        @Override
        public void uShkeput() {
            gjendjet.add("shkeputur");
        }

        @Override
        public void uRilidh() {
            gjendjet.add("rilidhur");
        }

        @Override
        public void close() {
            lidhja.close();
        }
    }
}
