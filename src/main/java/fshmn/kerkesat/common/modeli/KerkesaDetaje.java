package fshmn.kerkesat.common.modeli;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/** Gjithçka për një kërkesë: formulari, dokumentet dhe historiku i komunikimeve. */
public record KerkesaDetaje(
        KerkesaPermbledhje permbledhje,
        Map<String, String> fushat,
        String pershkrimi,
        List<DokumentInfo> dokumentet,
        List<ZeriHistorikut> historiku) implements Serializable {
}
