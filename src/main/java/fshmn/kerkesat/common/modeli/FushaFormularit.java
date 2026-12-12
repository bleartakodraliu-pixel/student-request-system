package fshmn.kerkesat.common.modeli;

import java.util.List;

/**
 * Përshkrimi i një fushe të formularit. Klienti e përdor për ta vizatuar fushën,
 * ndërsa serveri e përdor të njëjtin përshkrim për ta validuar vlerën.
 */
public record FushaFormularit(String celesi, String etiketa, Tipi tipi, List<String> opsionet) {

    public enum Tipi { TEKST, NUMER, DATE, ZGJEDHJE }

    static FushaFormularit tekst(String celesi, String etiketa) {
        return new FushaFormularit(celesi, etiketa, Tipi.TEKST, List.of());
    }

    static FushaFormularit numer(String celesi, String etiketa) {
        return new FushaFormularit(celesi, etiketa, Tipi.NUMER, List.of());
    }

    static FushaFormularit date(String celesi, String etiketa) {
        return new FushaFormularit(celesi, etiketa, Tipi.DATE, List.of());
    }

    static FushaFormularit zgjedhje(String celesi, String etiketa, String... opsionet) {
        return new FushaFormularit(celesi, etiketa, Tipi.ZGJEDHJE, List.of(opsionet));
    }
}
