package fshmn.kerkesat.client.rrjeti;

import fshmn.kerkesat.common.protokolli.KodiPergjigjes;

/** Serveri u përgjigj, por e refuzoi veprimin. */
public class GabimServeri extends Exception {
    private static final long serialVersionUID = 1L;

    private final KodiPergjigjes kodi;

    public GabimServeri(KodiPergjigjes kodi, String mesazhi) {
        super(mesazhi);
        this.kodi = kodi;
    }

    public KodiPergjigjes kodi() {
        return kodi;
    }
}
