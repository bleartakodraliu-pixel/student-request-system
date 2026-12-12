package fshmn.kerkesat.client.gui;

import fshmn.kerkesat.common.modeli.Statusi;

import java.awt.Color;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Ngjyrat dhe formatimet e përbashkëta të ndërfaqes. */
final class Stili {

    static final Color KRYESORE = new Color(0x1F3A5F);
    static final Color TEKST_I_ZBEHTE = new Color(0x667085);
    static final Color GABIM = new Color(0xB42318);
    static final Color NE_RREGULL = new Color(0x067647);

    private static final DateTimeFormatter KOHA =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    private Stili() {
    }

    static String koha(Instant koha) {
        return KOHA.format(koha);
    }

    static Color ngjyra(Statusi statusi) {
        return switch (statusi) {
            case PARAQITUR -> new Color(0x475467);
            case NE_SHQYRTIM -> new Color(0x175CD3);
            case KERKON_PLOTESIM -> new Color(0xB54708);
            case TE_PERGJEGJESI -> new Color(0x6941C6);
            case APROVUAR -> NE_RREGULL;
            case REFUZUAR -> GABIM;
        };
    }

    static String hex(Color ngjyra) {
        return String.format("#%06X", ngjyra.getRGB() & 0xFFFFFF);
    }

    static String madhesia(long bajta) {
        if (bajta < 1024) {
            return bajta + " B";
        }
        return bajta < 1024 * 1024
                ? Math.round(bajta / 1024.0) + " KB"
                : String.format("%.1f MB", bajta / (1024.0 * 1024));
    }
}
