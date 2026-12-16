package fshmn.kerkesat.server.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.modeli.Roli;

/** Pyetjet SQL për tabelën {@code perdoruesit}. */
///Klasa PerdoruesiDao shërben për komunikimin me tabelën perdoruesit në databazën SQLite.
//  Ajo përmban komandat SQL për kërkimin, kontrollimin dhe regjistrimin e përdoruesve."
public class PerdoruesiDao {

    public record PerdoruesiMeHash(PerdoruesiInfo info, String hash) {
    }

    //gjej() – Kërkon një përdorues në databazë përmes username-it. Nëse e gjen, kthen të dhënat e tij dhe hash-in e fjalëkalimit.
    //  Nëse nuk e gjen, kthen Optional.empty().
    public Optional<PerdoruesiMeHash> gjej(Connection lidhja, String username) throws SQLException {
        String sql = "SELECT id, username, emri_plote, roli, fjalekalimi_hash FROM perdoruesit WHERE username = ?";
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setString(1, username);
            try (ResultSet r = urdheri.executeQuery()) {
                if (!r.next()) {
                    return Optional.empty();
                }
                PerdoruesiInfo info = new PerdoruesiInfo(
                        r.getLong("id"),
                        r.getString("username"),
                        r.getString("emri_plote"),
                        Roli.valueOf(r.getString("roli")));
                return Optional.of(new PerdoruesiMeHash(info, r.getString("fjalekalimi_hash")));
            }
        }
    }

    //Merr ID-të e të gjithë përdoruesve që kanë një rol të caktuar, për shembull të gjithë studentët ose administratorët.
    public List<Long> idMeRol(Connection lidhja, Roli roli) throws SQLException {
        try (PreparedStatement urdheri = lidhja.prepareStatement("SELECT id FROM perdoruesit WHERE roli = ?")) {
            urdheri.setString(1, roli.name());
            try (ResultSet r = urdheri.executeQuery()) {
                List<Long> idte = new ArrayList<>();
                while (r.next()) {
                    idte.add(r.getLong(1));
                }
                return idte;
            }
        }
    }

    public boolean kaPerdorues(Connection lidhja) throws SQLException {
        try (PreparedStatement urdheri = lidhja.prepareStatement("SELECT 1 FROM perdoruesit LIMIT 1");
             ResultSet r = urdheri.executeQuery()) {
            return r.next();
        }
    }

    public void shto(Connection lidhja, String username, String emriPlote, Roli roli, String hash)
            throws SQLException {
        String sql = "INSERT INTO perdoruesit (username, emri_plote, roli, fjalekalimi_hash) VALUES (?, ?, ?, ?)";
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setString(1, username);
            urdheri.setString(2, emriPlote);
            urdheri.setString(3, roli.name());
            urdheri.setString(4, hash);
            urdheri.executeUpdate();
        }
    }
}
