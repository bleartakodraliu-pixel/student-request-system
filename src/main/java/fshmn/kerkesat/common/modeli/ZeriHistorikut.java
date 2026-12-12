package fshmn.kerkesat.common.modeli;

import java.io.Serializable;
import java.time.Instant;

/** Një ngjarje në historikun e kërkesës: ndryshim statusi ose mesazh. */
public record ZeriHistorikut(
        Instant koha,
        String autori,
        Roli roliAutorit,
        Lloji lloji,
        Statusi statusiRi,
        String teksti) implements Serializable {

    /** Për MESAZH, {@code statusiRi} është null. */
    public enum Lloji { STATUS, MESAZH }
}
