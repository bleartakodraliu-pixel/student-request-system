package fshmn.kerkesat.server.db;

/** Gabim teknik i databazës. Klienti merr vetëm mesazh të përgjithshëm; hollësitë shkojnë në log. */
public class GabimDatabaze extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public GabimDatabaze(String mesazhi, Throwable shkaku) {
        super(mesazhi, shkaku);
    }
}
