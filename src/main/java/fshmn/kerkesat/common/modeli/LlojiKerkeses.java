package fshmn.kerkesat.common.modeli;

import static fshmn.kerkesat.common.modeli.FushaFormularit.date;
import static fshmn.kerkesat.common.modeli.FushaFormularit.numer;
import static fshmn.kerkesat.common.modeli.FushaFormularit.tekst;
import static fshmn.kerkesat.common.modeli.FushaFormularit.zgjedhje;

import java.util.List;

/**
 * Llojet e kërkesave administrative. Secili lloj e ka formularin e vet.
 * Për të shtuar një lloj të ri mjafton një konstante e re këtu: formulari në klient
 * dhe validimi në server ndërtohen vetë nga lista e fushave.
 */
public enum LlojiKerkeses {
    VERTETIM_STUDENTI("Vërtetim i statusit të studentit", false,
            zgjedhje("qellimi", "Qëllimi", "Bursë", "Punësim", "Vizë", "Konvikt", "Tjetër"),
            zgjedhje("gjuha", "Gjuha", "Shqip", "Anglisht"),
            numer("kopje", "Numri i kopjeve")),

    TRANSKRIPT_NOTASH("Transkript i notave", false,
            zgjedhje("niveli", "Niveli i studimeve", "Bachelor", "Master"),
            zgjedhje("gjuha", "Gjuha", "Shqip", "Anglisht"),
            numer("kopje", "Numri i kopjeve")),

    SHTYRJE_PROVIMI("Shtyrje e provimit", true,
            tekst("lenda", "Lënda"),
            date("data_provimit", "Data e provimit")),

    NDERRIM_GRUPI("Ndërrim i grupit", false,
            tekst("grupi_aktual", "Grupi aktual"),
            tekst("grupi_kerkuar", "Grupi i kërkuar")),

    NJOHJE_PROVIMEVE("Njohje e provimeve (transferim ECTS)", true,
            tekst("institucioni", "Institucioni"),
            tekst("lendet", "Lëndët"),
            numer("ects", "ECTS gjithsej")),

    PEZULLIM_STUDIMEVE("Pezullim i studimeve", false,
            date("nga_data", "Nga data"),
            date("deri_data", "Deri më datë")),

    TJETER("Kërkesë tjetër", false,
            tekst("titulli", "Titulli i kërkesës"));

    private final String etiketa;
    private final boolean kerkonDokument;
    private final List<FushaFormularit> fushat;

    LlojiKerkeses(String etiketa, boolean kerkonDokument, FushaFormularit... fushat) {
        this.etiketa = etiketa;
        this.kerkonDokument = kerkonDokument;
        this.fushat = List.of(fushat);
    }

    public String etiketa() {
        return etiketa;
    }

    /** A është i detyrueshëm së paku një dokument (p.sh. raporti mjekësor)? */
    public boolean kerkonDokument() {
        return kerkonDokument;
    }

    public List<FushaFormularit> fushat() {
        return fushat;
    }

    @Override
    public String toString() {
        return etiketa;
    }
}
