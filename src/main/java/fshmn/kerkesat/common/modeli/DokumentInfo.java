package fshmn.kerkesat.common.modeli;

import java.io.Serializable;
import java.time.Instant;

/** Metadata e një dokumenti të ruajtur; përmbajtja shkarkohet veç me SHKARKO_DOKUMENT. */
public record DokumentInfo(long id, String emri, long madhesia, String sha256, Instant ngarkuar)
        implements Serializable {
}
