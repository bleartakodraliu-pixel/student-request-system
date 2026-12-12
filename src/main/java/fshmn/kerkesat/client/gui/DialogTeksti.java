package fshmn.kerkesat.client.gui;

import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Window;
import java.io.Serializable;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/** Dialog me një tekst të detyrueshëm (arsyetim, rekomandim, plotësim) dhe, sipas nevojës, dokumente. */
class DialogTeksti extends DialogDergimi {
    private static final long serialVersionUID = 1L;

    private final JTextArea teksti = fushaTekstit(6);
    private final PaneliDokumenteve dokumentet;
    private final transient BiFunction<String, List<DokumentMePermbajtje>, CompletableFuture<Serializable>> dergimi;

    DialogTeksti(Window prindi, String titulli, String pyetja, String butoni, Color ngjyra, boolean meDokumente,
                 BiFunction<String, List<DokumentMePermbajtje>, CompletableFuture<Serializable>> dergimi) {
        super(prindi, titulli, butoni, ngjyra);
        this.dergimi = dergimi;
        this.dokumentet = new PaneliDokumenteve();

        JPanel paneli = new JPanel(new BorderLayout(0, 8));
        paneli.add(new JLabel(pyetja), BorderLayout.NORTH);
        paneli.add(meRrotullim(teksti), BorderLayout.CENTER);
        if (meDokumente) {
            paneli.add(dokumentet, BorderLayout.SOUTH);
        }
        nderto(paneli);
    }

    @Override
    CompletableFuture<Serializable> dergo() {
        String vlera = teksti.getText().trim();
        return dokumentet.lexo().thenCompose(skedaret -> dergimi.apply(vlera, skedaret));
    }
}
