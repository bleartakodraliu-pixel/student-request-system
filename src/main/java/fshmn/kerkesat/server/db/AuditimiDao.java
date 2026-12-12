package fshmn.kerkesat.server.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;

/** Regjistron kush, kur, nga cila adresë dhe me çfarë rezultati kreu një operacion të rëndësishëm. */
public class AuditimiDao {

    public void shto(Connection lidhja, String perdoruesi, String adresa, String veprimi, String rezultati,
                     String detaje) throws SQLException {
        String sql = """
                INSERT INTO auditimi (koha, perdoruesi, adresa, veprimi, rezultati, detaje)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement urdheri = lidhja.prepareStatement(sql)) {
            urdheri.setString(1, Instant.now().toString());
            urdheri.setString(2, perdoruesi);
            urdheri.setString(3, adresa);
            urdheri.setString(4, veprimi);
            urdheri.setString(5, rezultati);
            urdheri.setString(6, detaje);
            urdheri.executeUpdate();
        }
    }
}
