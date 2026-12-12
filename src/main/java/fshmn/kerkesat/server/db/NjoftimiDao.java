package fshmn.kerkesat.server.db;

import fshmn.kerkesat.common.modeli.Njoftimi;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Pyetjet SQL për tabelën {@code njoftimet}. */
public class NjoftimiDao {

    private static final int MAX_NE_LISTE = 50;

    public Njoftimi shto(Connection lidhja, long perdoruesiId, long kerkesaId, String teksti, Instant koha)
            throws SQLException {
        String sql = "INSERT INTO njoftimet (perdoruesi_id, kerkesa_id, teksti, koha) VALUES (?, ?, ?, ?)";
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            urdheri.setLong(1, perdoruesiId);
            urdheri.setLong(2, kerkesaId);
            urdheri.setString(3, teksti);
            urdheri.setString(4, koha.toString());
            urdheri.executeUpdate();
            try (ResultSet celesat = urdheri.getGeneratedKeys()) {
                celesat.next();
                return new Njoftimi(celesat.getLong(1), kerkesaId, teksti, koha, false);
            }
        }
    }

    public List<Njoftimi> ePerdoruesit(Connection lidhja, long perdoruesiId) throws SQLException {
        String sql = "SELECT * FROM njoftimet WHERE perdoruesi_id = ? ORDER BY id DESC LIMIT " + MAX_NE_LISTE;
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setLong(1, perdoruesiId);
            try (ResultSet r = urdheri.executeQuery()) {
                List<Njoftimi> lista = new ArrayList<>();
                while (r.next()) {
                    lista.add(new Njoftimi(
                            r.getLong("id"),
                            r.getLong("kerkesa_id"),
                            r.getString("teksti"),
                            Instant.parse(r.getString("koha")),
                            r.getBoolean("lexuar")));
                }
                return lista;
            }
        }
    }

    /** Vetëm deri te {@code deriTeId}: njoftimet që erdhën pas tij përdoruesi ende nuk i ka parë. */
    public void shenoTeLexuara(Connection lidhja, long perdoruesiId, long deriTeId) throws SQLException {
        String sql = "UPDATE njoftimet SET lexuar = 1 WHERE perdoruesi_id = ? AND id <= ?";
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setLong(1, perdoruesiId);
            urdheri.setLong(2, deriTeId);
            urdheri.executeUpdate();
        }
    }
}
