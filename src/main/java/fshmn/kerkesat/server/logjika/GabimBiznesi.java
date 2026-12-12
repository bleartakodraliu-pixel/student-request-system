package fshmn.kerkesat.server.logjika;

import fshmn.kerkesat.common.protokolli.KodiPergjigjes;

/** Veprim që nuk lejohet nga rregullat. Kodi dhe mesazhi i kthehen klientit si përgjigje. */
public class GabimBiznesi extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final KodiPergjigjes kodi;

    public GabimBiznesi(KodiPergjigjes kodi, String mesazhi) {
        super(mesazhi);
        this.kodi = kodi;
    }

    public KodiPergjigjes kodi() {
        return kodi;
    }
}
