package fshmn.kerkesat.client.gui;

import fshmn.kerkesat.common.modeli.DokumentInfo;
import fshmn.kerkesat.common.modeli.FushaFormularit;
import fshmn.kerkesat.common.modeli.KerkesaDetaje;
import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.Statusi;
import fshmn.kerkesat.common.modeli.ZeriHistorikut;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** I kthen detajet e një kërkese në HTML për {@link javax.swing.JEditorPane}. */
final class PamjaDetajeve {

    static final String LIDHJA_DOKUMENTIT = "dokument:";

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private PamjaDetajeve() {
    }

    static String html(KerkesaDetaje detajet) {
        KerkesaPermbledhje k = detajet.permbledhje();
        StringBuilder h = new StringBuilder("<html><body>");
        h.append("<h1>").append(pastro(k.lloji().etiketa())).append("</h1>");
        h.append("<p class='zbehte'>Kërkesa #").append(k.id()).append(" &nbsp;·&nbsp; ")
                .append(pastro(k.studentiEmri())).append(" &nbsp;·&nbsp; ").append(Stili.koha(k.krijuar()))
                .append("</p>");
        h.append("<p><b><font color='").append(Stili.hex(Stili.ngjyra(k.statusi()))).append("'>● ")
                .append(k.statusi().etiketa()).append("</font></b>");
        if (k.administratoriEmri() != null) {
            h.append(" <span class='zbehte'>&nbsp;·&nbsp; Shqyrtuesi: ").append(pastro(k.administratoriEmri()))
                    .append("</span>");
        }
        h.append("</p>");

        h.append("<h2>Formulari</h2><table cellpadding='3' cellspacing='0'>");
        for (FushaFormularit fusha : k.lloji().fushat()) {
            h.append("<tr><td class='zbehte'>").append(pastro(fusha.etiketa())).append("</td><td>&nbsp;&nbsp;")
                    .append(pastro(vlera(fusha, detajet.fushat().getOrDefault(fusha.celesi(), "–"))))
                    .append("</td></tr>");
        }
        h.append("</table><p>").append(pastro(detajet.pershkrimi())).append("</p>");

        h.append("<h2>Dokumentet</h2>");
        if (detajet.dokumentet().isEmpty()) {
            h.append("<p class='zbehte'>Nuk ka dokumente të bashkëngjitura.</p>");
        }
        for (DokumentInfo d : detajet.dokumentet()) {
            h.append("<p><a href='").append(LIDHJA_DOKUMENTIT).append(d.id()).append("'>").append(pastro(d.emri()))
                    .append("</a> <span class='zbehte'>").append(Stili.madhesia(d.madhesia())).append("</span></p>");
        }

        h.append("<h2>Historiku i komunikimeve</h2>");
        for (ZeriHistorikut zeri : detajet.historiku()) {
            h.append(zeri(zeri));
        }
        return h.append("</body></html>").toString();
    }

    private static String zeri(ZeriHistorikut zeri) {
        boolean eshteStatus = zeri.lloji() == ZeriHistorikut.Lloji.STATUS;
        Statusi statusi = zeri.statusiRi();
        String ngjyra = eshteStatus ? Stili.hex(Stili.ngjyra(statusi)) : "#98A2B3";
        String titulli = eshteStatus ? statusi.etiketa() : "Mesazh";
        return "<table width='100%' cellpadding='0' cellspacing='0'><tr>"
                + "<td width='3' bgcolor='" + ngjyra + "'></td><td width='9'></td><td>"
                + "<b><font color='" + ngjyra + "'>" + titulli + "</font></b>"
                + " <span class='zbehte'>&nbsp;" + pastro(zeri.autori()) + " (" + zeri.roliAutorit().etiketa()
                + ") &nbsp;·&nbsp; " + Stili.koha(zeri.koha()) + "</span><br>"
                + pastro(zeri.teksti()) + "</td></tr></table><div class='ndarja'></div>";
    }

    private static String vlera(FushaFormularit fusha, String vlera) {
        return fusha.tipi() == FushaFormularit.Tipi.DATE ? LocalDate.parse(vlera).format(DATA) : vlera;
    }

    /** Teksti i përdoruesit nuk guxon të interpretohet si HTML (p.sh. një etiketë img e futur në përshkrim). */
    static String pastro(String teksti) {
        return teksti.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("\n", "<br>");
    }
}
