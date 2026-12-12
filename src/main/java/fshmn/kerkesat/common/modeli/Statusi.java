package fshmn.kerkesat.common.modeli;

/**
 * Gjendjet e një kërkese. Kalimet ndërmjet tyre i kryen serveri (shih Kalimi në server.logjika).
 *
 * <pre>
 * PARAQITUR -> NE_SHQYRTIM -> TE_PERGJEGJESI -> APROVUAR | REFUZUAR
 *                 |   ^
 *                 v   |
 *            KERKON_PLOTESIM
 * </pre>
 */
public enum Statusi {
    PARAQITUR("E paraqitur"),
    NE_SHQYRTIM("Në shqyrtim"),
    KERKON_PLOTESIM("Kërkon plotësim"),
    TE_PERGJEGJESI("Te përgjegjësi"),
    APROVUAR("E aprovuar"),
    REFUZUAR("E refuzuar");

    private final String etiketa;

    Statusi(String etiketa) {
        this.etiketa = etiketa;
    }

    public String etiketa() {
        return etiketa;
    }

    /** Pas një statusi përfundimtar kërkesa nuk ndryshon më. */
    public boolean eshtePerfundimtar() {
        return this == APROVUAR || this == REFUZUAR;
    }
}
