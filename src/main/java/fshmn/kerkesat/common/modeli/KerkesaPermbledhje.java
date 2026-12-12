package fshmn.kerkesat.common.modeli;

import java.io.Serializable;
import java.time.Instant;

/**
 * Një rresht i listës së kërkesave.
 *
 * @param versioni rritet me 1 për çdo ndryshim statusi. Klienti e kthen mbrapsht kur kërkon
 *                 një ndryshim, që serveri ta dallojë nëse klienti po vendos mbi gjendje të vjetruar.
 * @param administratoriId 0 kur kërkesën ende nuk e ka marrë askush
 */
public record KerkesaPermbledhje(
        long id,
        LlojiKerkeses lloji,
        Statusi statusi,
        int versioni,
        long studentiId,
        String studentiEmri,
        long administratoriId,
        String administratoriEmri,
        Instant krijuar,
        Instant ndryshuar) implements Serializable {
}
