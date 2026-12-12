package fshmn.kerkesat.common.modeli;

import java.io.Serializable;
import java.time.Instant;

/** Njoftim për një përdorues. Ruhet në databazë, prandaj e pret edhe kur ai nuk është i lidhur. */
public record Njoftimi(long id, long kerkesaId, String teksti, Instant koha, boolean lexuar)
        implements Serializable {
}
