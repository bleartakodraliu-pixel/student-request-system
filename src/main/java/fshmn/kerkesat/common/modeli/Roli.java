package fshmn.kerkesat.common.modeli;

/** Rolet e përdoruesve. Çdo rol ka veprime të ndryshme në server dhe pamje të ndryshme në klient. */
public enum Roli {
    STUDENT("Student"),
    ADMINISTRATE("Administrata"),
    PERGJEGJES("Përgjegjësi");

    private final String etiketa;

    Roli(String etiketa) {
        this.etiketa = etiketa;
    }

    public String etiketa() {
        return etiketa;
    }
}
