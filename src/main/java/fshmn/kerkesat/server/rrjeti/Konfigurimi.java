package fshmn.kerkesat.server.rrjeti;

import fshmn.kerkesat.common.protokolli.Protokolli;

import java.nio.file.Path;

/**
 * @param porti      0 = sistemi operativ zgjedh një port të lirë (përdoret në teste)
 * @param dosja      ku ruhen databaza dhe dokumentet
 * @param maxKliente sa klientë mund të jenë të lidhur njëkohësisht
 */
public record Konfigurimi(int porti, Path dosja, int maxKliente, int kohaPaAktivitetMs) {

    public static Konfigurimi standard(int porti, Path dosja) {
        return new Konfigurimi(porti, dosja, 50, Protokolli.KOHA_PA_AKTIVITET_MS);
    }
}
