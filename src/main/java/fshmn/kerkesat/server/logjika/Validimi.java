package fshmn.kerkesat.server.logjika;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;
import fshmn.kerkesat.common.modeli.FushaFormularit;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.common.protokolli.Ngarkesat.KerkeseERe;
import fshmn.kerkesat.common.protokolli.Protokolli;

/** Kontrollon të dhënat që vijnë nga klienti. Serveri nuk i beson klientit as kur GUI-ja i ka kontrolluar. */
//Kjo klasë është përgjegjëse për kontrollimin dhe validimin e të dhënave që klienti ia dërgon serverit, para se ato të ruhen në databazë.
public final class Validimi {

    private static final int MAX_TEKSTI = 2000;
    private static final int MAX_FUSHA = 200;
    private static final int MAX_DOKUMENTE = 5;

    private Validimi() {
    }

    public static void kerkesen(KerkeseERe eRe) {
        kerko(eRe.kodiKlientit() != null && eRe.lloji() != null && eRe.fushat() != null,
                "Formulari nuk është i plotë.");
        tekstin("Përshkrimi", eRe.pershkrimi());

        Map<String, String> vlerat = eRe.fushat();
        List<FushaFormularit> fushat = eRe.lloji().fushat();
        for (FushaFormularit fusha : fushat) {
            fushen(fusha, vlerat.get(fusha.celesi()));
        }
        kerko(vlerat.size() == fushat.size(), "Formulari ka fusha të panjohura.");

        dokumentet(eRe.dokumentet());
        kerko(!eRe.lloji().kerkonDokument() || !eRe.dokumentet().isEmpty(),
                "Për këtë lloj kërkese duhet bashkëngjitur së paku një dokument.");
    }

    private static void fushen(FushaFormularit fusha, String vlera) {
        kerko(vlera != null && !vlera.isBlank(), "Fusha \"" + fusha.etiketa() + "\" është e detyrueshme.");
        kerko(vlera.length() <= MAX_FUSHA, "Fusha \"" + fusha.etiketa() + "\" është shumë e gjatë.");
        boolean eVlefshme = switch (fusha.tipi()) {
            case TEKST -> true;
            case NUMER -> vlera.matches("[1-9][0-9]{0,2}");
            case DATE -> eshteDate(vlera);
            case ZGJEDHJE -> fusha.opsionet().contains(vlera);
        };
        kerko(eVlefshme, "Vlera e fushës \"" + fusha.etiketa() + "\" nuk është e vlefshme.");
    }

    private static boolean eshteDate(String vlera) {
        try {
            LocalDate.parse(vlera);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    public static void tekstin(String emri, String teksti) {
        kerko(teksti != null && !teksti.isBlank(), emri + " nuk guxon të jetë bosh.");
        kerko(teksti.length() <= MAX_TEKSTI, emri + " nuk guxon të ketë më shumë se " + MAX_TEKSTI + " shkronja.");
    }

    public static void dokumentet(List<DokumentMePermbajtje> dokumentet) {
        kerko(dokumentet != null, "Lista e dokumenteve mungon.");
        kerko(dokumentet.size() <= MAX_DOKUMENTE, "Lejohen më së shumti " + MAX_DOKUMENTE + " dokumente.");
        long gjithsej = 0;
        for (DokumentMePermbajtje dokumenti : dokumentet) {
            kerko(dokumenti != null && dokumenti.emri() != null && dokumenti.permbajtja() != null,
                    "Dokument i pavlefshëm.");
            String emri = dokumenti.emri();
            // Emri nuk përdoret si shteg në serverin tonë, por kontrollohet që të jetë i sigurt edhe për shkarkuesin.
            kerko(!emri.isBlank() && emri.length() <= 150 && !emri.matches(".*[/\\\\\\p{Cntrl}].*"),
                    "Emri i dokumentit nuk është i vlefshëm.");
            int madhesia = dokumenti.permbajtja().length;
            kerko(madhesia > 0 && madhesia <= Protokolli.MAX_DOKUMENTI,
                    "Dokumenti \"" + emri + "\" duhet të jetë ndërmjet 1 bajti dhe 5 MB.");
            kerko(permbajtjaIPergjigjetEmrit(emri, dokumenti.permbajtja()),
                    "Dokumenti \"" + emri + "\" nuk është PDF, PNG, JPG ose DOCX i vlefshëm.");
            gjithsej += madhesia;
        }
        kerko(gjithsej <= Protokolli.MAX_DOKUMENTET_GJITHSEJ, "Dokumentet së bashku nuk guxojnë të kalojnë 10 MB.");
    }

    /** Krahason prapashtesën me bajtat e parë: një .exe i riemëruar në .pdf nuk kalon. */
    private static boolean permbajtjaIPergjigjetEmrit(String emri, byte[] bajtat) {
        String prapashtesa = emri.substring(emri.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        return switch (prapashtesa) {
            case "pdf" -> fillonMe(bajtat, "%PDF");
            case "png" -> fillonMe(bajtat, "\u0089PNG");
            case "jpg", "jpeg" -> fillonMe(bajtat, "ÿØÿ");
            case "docx" -> fillonMe(bajtat, "PK");
            default -> false;
        };
    }

    private static boolean fillonMe(byte[] bajtat, String fillimi) {
        byte[] pritet = fillimi.getBytes(StandardCharsets.ISO_8859_1);
        if (bajtat.length < pritet.length) {
            return false;
        }
        for (int i = 0; i < pritet.length; i++) {
            if (bajtat[i] != pritet[i]) {
                return false;
            }
        }
        return true;
    }

    private static void kerko(boolean kushti, String mesazhi) {
        if (!kushti) {
            throw new GabimBiznesi(KodiPergjigjes.E_PAVLEFSHME, mesazhi);
        }
    }
}
