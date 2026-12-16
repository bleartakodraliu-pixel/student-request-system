package fshmn.kerkesat.server.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import fshmn.kerkesat.common.modeli.DokumentInfo;
import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.LlojiKerkeses;
import fshmn.kerkesat.common.modeli.Roli;
import fshmn.kerkesat.common.modeli.Statusi;
import fshmn.kerkesat.common.modeli.ZeriHistorikut;
import fshmn.kerkesat.common.protokolli.Ngarkesat.KerkeseERe;

/**
 * Pyetjet SQL për kërkesat, fushat, dokumentet, vendimet dhe historikun.
 * Të gjitha metodat e marrin lidhjen si parametër, që disa prej tyre të hyjnë në një transaksion të vetëm.
 * Kjo klasë është përgjegjëse për komunikimin me databazën në lidhje me kërkesat e studentëve.

Ajo përdor konceptin DAO (Data Access Object), që do të thotë se e ndan logjikën e komunikimit me databazën nga logjika kryesore e aplikacionit.
 */
public class KerkesaDao {

    /** Dokument i shkruar në disk, por ende i paregjistruar në databazë. */
    public record DokumentIRuajtur(String emri, String emriNeDisk, long madhesia, String sha256) {
    }

    private static final String ZGJIDH_PERMBLEDHJE = """
            SELECT k.*, s.emri_plote AS studenti, a.emri_plote AS administratori
            FROM kerkesat k
            JOIN perdoruesit s ON s.id = k.studenti_id
            LEFT JOIN perdoruesit a ON a.id = k.administratori_id
            """;

    public long shto(Connection lidhja, long studentiId, KerkeseERe eRe, Instant koha) throws SQLException {
        String sql = """
                INSERT INTO kerkesat (kodi_klientit, studenti_id, lloji, pershkrimi, statusi, krijuar, ndryshuar)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        long id;
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            urdheri.setString(1, eRe.kodiKlientit().toString());
            urdheri.setLong(2, studentiId);
            urdheri.setString(3, eRe.lloji().name());
            urdheri.setString(4, eRe.pershkrimi());
            urdheri.setString(5, Statusi.PARAQITUR.name());
            urdheri.setString(6, koha.toString());
            urdheri.setString(7, koha.toString());
            urdheri.executeUpdate();
            try (ResultSet celesat = urdheri.getGeneratedKeys()) {
                celesat.next();
                id = celesat.getLong(1);
            }
        }
        String sqlFusha = "INSERT INTO kerkesa_fushat (kerkesa_id, celesi, vlera) VALUES (?, ?, ?)";
        try (PreparedStatement urdheri = lidhja.prepareStatement(sqlFusha)) {
            for (Map.Entry<String, String> fusha : eRe.fushat().entrySet()) {
                urdheri.setLong(1, id);
                urdheri.setString(2, fusha.getKey());
                urdheri.setString(3, fusha.getValue());
                urdheri.addBatch();
            }
            urdheri.executeBatch();
        }
        return id;
    }

    /**
     * Ndryshon statusin vetëm nëse versioni është ende ai që priste thirrësi (optimistic locking).
     *
     * @return false nëse dikush tjetër e ka ndryshuar kërkesën ndërkohë
     */
    public boolean ndryshoStatusin(Connection lidhja, long id, int versioniIPritur, Statusi iRi,
                                   long administratoriId, Instant koha) throws SQLException {
        String sql = """
                UPDATE kerkesat
                SET statusi = ?, administratori_id = ?, ndryshuar = ?, versioni = versioni + 1
                WHERE id = ? AND versioni = ?
                """;
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setString(1, iRi.name());
            urdheri.setLong(2, administratoriId);
            urdheri.setString(3, koha.toString());
            urdheri.setLong(4, id);
            urdheri.setInt(5, versioniIPritur);
            return urdheri.executeUpdate() == 1;
        }
    }

    public Optional<KerkesaPermbledhje> gjej(Connection lidhja, long id) throws SQLException {
        return lexoListen(lidhja, "WHERE k.id = ?", id).stream().findFirst();
    }

    public Optional<KerkesaPermbledhje> gjejMeKod(Connection lidhja, UUID kodiKlientit) throws SQLException {
        return lexoListen(lidhja, "WHERE k.kodi_klientit = ?", kodiKlientit.toString()).stream().findFirst();
    }

    public List<KerkesaPermbledhje> eStudentit(Connection lidhja, long studentiId) throws SQLException {
        return lexoListen(lidhja, "WHERE k.studenti_id = ? ORDER BY k.id DESC", studentiId);
    }

    public List<KerkesaPermbledhje> teGjitha(Connection lidhja) throws SQLException {
        return lexoListen(lidhja, "ORDER BY k.id DESC");
    }

    private List<KerkesaPermbledhje> lexoListen(Connection lidhja, String kushti, Object... parametrat)
            throws SQLException {
        try (PreparedStatement urdheri = lidhja.prepareStatement(ZGJIDH_PERMBLEDHJE + kushti)) {
            for (int i = 0; i < parametrat.length; i++) {
                urdheri.setObject(i + 1, parametrat[i]);
            }
            try (ResultSet r = urdheri.executeQuery()) {
                List<KerkesaPermbledhje> lista = new ArrayList<>();
                while (r.next()) {
                    lista.add(new KerkesaPermbledhje(
                            r.getLong("id"),
                            LlojiKerkeses.valueOf(r.getString("lloji")),
                            Statusi.valueOf(r.getString("statusi")),
                            r.getInt("versioni"),
                            r.getLong("studenti_id"),
                            r.getString("studenti"),
                            r.getLong("administratori_id"),
                            r.getString("administratori"),
                            Instant.parse(r.getString("krijuar")),
                            Instant.parse(r.getString("ndryshuar"))));
                }
                return lista;
            }
        }
    }

    public String pershkrimi(Connection lidhja, long kerkesaId) throws SQLException {
        try (PreparedStatement urdheri = lidhja.prepareStatement("SELECT pershkrimi FROM kerkesat WHERE id = ?")) {
            urdheri.setLong(1, kerkesaId);
            try (ResultSet r = urdheri.executeQuery()) {
                return r.next() ? r.getString(1) : "";
            }
        }
    }

    public Map<String, String> fushat(Connection lidhja, long kerkesaId) throws SQLException {
        String sql = "SELECT celesi, vlera FROM kerkesa_fushat WHERE kerkesa_id = ?";
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setLong(1, kerkesaId);
            try (ResultSet r = urdheri.executeQuery()) {
                Map<String, String> fushat = new LinkedHashMap<>();
                while (r.next()) {
                    fushat.put(r.getString("celesi"), r.getString("vlera"));
                }
                return fushat;
            }
        }
    }

    // --- Dokumentet ---

    public void shtoDokumentet(Connection lidhja, long kerkesaId, List<DokumentIRuajtur> dokumentet, Instant koha)
            throws SQLException {
        String sql = """
                INSERT INTO dokumentet (kerkesa_id, emri, emri_ne_disk, madhesia, sha256, ngarkuar)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            for (DokumentIRuajtur d : dokumentet) {
                urdheri.setLong(1, kerkesaId);
                urdheri.setString(2, d.emri());
                urdheri.setString(3, d.emriNeDisk());
                urdheri.setLong(4, d.madhesia());
                urdheri.setString(5, d.sha256());
                urdheri.setString(6, koha.toString());
                urdheri.addBatch();
            }
            urdheri.executeBatch();
        }
    }

    public List<DokumentInfo> dokumentet(Connection lidhja, long kerkesaId) throws SQLException {
        String sql = "SELECT * FROM dokumentet WHERE kerkesa_id = ? ORDER BY id";
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setLong(1, kerkesaId);
            try (ResultSet r = urdheri.executeQuery()) {
                List<DokumentInfo> lista = new ArrayList<>();
                while (r.next()) {
                    lista.add(new DokumentInfo(
                            r.getLong("id"),
                            r.getString("emri"),
                            r.getLong("madhesia"),
                            r.getString("sha256"),
                            Instant.parse(r.getString("ngarkuar"))));
                }
                return lista;
            }
        }
    }

    public record VendiDokumentit(long kerkesaId, DokumentIRuajtur dokumenti) {
    }

    public Optional<VendiDokumentit> gjejDokumentin(Connection lidhja, long dokumentiId) throws SQLException {
        try (PreparedStatement urdheri = lidhja.prepareStatement("SELECT * FROM dokumentet WHERE id = ?")) {
            urdheri.setLong(1, dokumentiId);
            try (ResultSet r = urdheri.executeQuery()) {
                if (!r.next()) {
                    return Optional.empty();
                }
                return Optional.of(new VendiDokumentit(r.getLong("kerkesa_id"), new DokumentIRuajtur(
                        r.getString("emri"),
                        r.getString("emri_ne_disk"),
                        r.getLong("madhesia"),
                        r.getString("sha256"))));
            }
        }
    }

    // --- Vendimi dhe historiku ---

    public void shtoVendimin(Connection lidhja, long kerkesaId, long pergjegjesiId, Statusi vendimi,
                             String arsyetimi, Instant koha) throws SQLException {
        String sql = """
                INSERT INTO vendimet (kerkesa_id, pergjegjesi_id, vendimi, arsyetimi, koha)
                VALUES (?, ?, ?, ?, ?)
                """;
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setLong(1, kerkesaId);
            urdheri.setLong(2, pergjegjesiId);
            urdheri.setString(3, vendimi.name());
            urdheri.setString(4, arsyetimi);
            urdheri.setString(5, koha.toString());
            urdheri.executeUpdate();
        }
    }

    /** @param statusiRi null kur zëri është mesazh e jo ndryshim statusi */
    public void shtoNeHistorik(Connection lidhja, long kerkesaId, long autoriId, Statusi statusiRi,
                               String teksti, Instant koha) throws SQLException {
        String sql = """
                INSERT INTO historiku (kerkesa_id, autori_id, lloji, statusi_ri, teksti, koha)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        ZeriHistorikut.Lloji lloji =
                statusiRi == null ? ZeriHistorikut.Lloji.MESAZH : ZeriHistorikut.Lloji.STATUS;
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setLong(1, kerkesaId);
            urdheri.setLong(2, autoriId);
            urdheri.setString(3, lloji.name());
            urdheri.setString(4, statusiRi == null ? null : statusiRi.name());
            urdheri.setString(5, teksti);
            urdheri.setString(6, koha.toString());
            urdheri.executeUpdate();
        }
    }

    public List<ZeriHistorikut> historiku(Connection lidhja, long kerkesaId) throws SQLException {
        String sql = """
                SELECT h.*, p.emri_plote, p.roli
                FROM historiku h JOIN perdoruesit p ON p.id = h.autori_id
                WHERE h.kerkesa_id = ? ORDER BY h.id
                """;
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setLong(1, kerkesaId);
            try (ResultSet r = urdheri.executeQuery()) {
                List<ZeriHistorikut> lista = new ArrayList<>();
                while (r.next()) {
                    String statusiRi = r.getString("statusi_ri");
                    lista.add(new ZeriHistorikut(
                            Instant.parse(r.getString("koha")),
                            r.getString("emri_plote"),
                            Roli.valueOf(r.getString("roli")),
                            ZeriHistorikut.Lloji.valueOf(r.getString("lloji")),
                            statusiRi == null ? null : Statusi.valueOf(statusiRi),
                            r.getString("teksti")));
                }
                return lista;
            }
        }
    }
}
