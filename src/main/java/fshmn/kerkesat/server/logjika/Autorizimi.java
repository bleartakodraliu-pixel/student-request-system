package fshmn.kerkesat.server.logjika;

import static fshmn.kerkesat.common.modeli.Roli.*;

import java.util.Set;

import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.modeli.Roli;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.common.protokolli.Veprimi;

/**
 * Kush çka guxon të bëjë. Kontrolli bëhet gjithmonë në server; fshehja e butonave në klient është vetëm
 * lehtësi për përdoruesin, jo mbrojtje.
 * Autorizimi është klasa që kontrollon se cilat veprime lejohen për secilin rol të përdoruesit dhe nëse përdoruesi ka të drejtë të shohë një kërkesë konkrete.

Në projekt kemi tri role: STUDENT, ADMINISTRATE dhe PERGJEGJES.
 */
public final class Autorizimi {

    private Autorizimi() {
    }

    /** Niveli i parë: a e lejon roli këtë veprim? */
    public static void kontrolloRolin(PerdoruesiInfo kush, Veprimi veprimi) {
        if (kush == null) {
            throw new GabimBiznesi(KodiPergjigjes.JO_I_KYCUR, "Duhet të kyçeni së pari.");
        }
        if (!roletELejuara(veprimi).contains(kush.roli())) {
            throw new GabimBiznesi(KodiPergjigjes.E_PAAUTORIZUAR,
                    "Roli " + kush.roli().etiketa() + " nuk e ka të drejtën për këtë veprim.");
        }
    }

    private static Set<Roli> roletELejuara(Veprimi veprimi) {
        return switch (veprimi) {
            case PARAQIT_KERKESE, PLOTESO_KERKESEN -> Set.of(STUDENT);
            case MERR_NE_SHQYRTIM, KERKO_PLOTESIM, DERGO_TE_PERGJEGJESI -> Set.of(ADMINISTRATE);
            case APROVO, REFUZO -> Set.of(PERGJEGJES);
            case HYR, PING, LISTO_KERKESAT, MERR_DETAJET, DERGO_MESAZH, SHKARKO_DOKUMENT,
                 LISTO_NJOFTIMET, SHENO_NJOFTIMET_LEXUAR -> Set.of(STUDENT, ADMINISTRATE, PERGJEGJES);
        };
    }

    /** Niveli i dytë: a guxon ky përdorues ta shohë këtë kërkesë konkrete? */
    public static boolean mundTaShohe(PerdoruesiInfo kush, KerkesaPermbledhje kerkesa) {
        return switch (kush.roli()) {
            case STUDENT -> kerkesa.studentiId() == kush.id();
            case ADMINISTRATE -> true;
            case PERGJEGJES -> switch (kerkesa.statusi()) {
                case TE_PERGJEGJESI, APROVUAR, REFUZUAR -> true;
                case PARAQITUR, NE_SHQYRTIM, KERKON_PLOTESIM -> false;
            };
        };
    }
}
