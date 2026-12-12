package fshmn.kerkesat.common.protokolli;

import java.io.Serializable;

/** Përgjigjja e serverit për një {@link Request} me të njëjtin {@code nr}. */
public record Response(long nr, KodiPergjigjes kodi, String mesazhi, Serializable teDhenat)
        implements Serializable {

    public static Response ok(long nr, Serializable teDhenat) {
        return new Response(nr, KodiPergjigjes.OK, null, teDhenat);
    }

    public static Response gabim(long nr, KodiPergjigjes kodi, String mesazhi) {
        return new Response(nr, kodi, mesazhi, null);
    }
}
