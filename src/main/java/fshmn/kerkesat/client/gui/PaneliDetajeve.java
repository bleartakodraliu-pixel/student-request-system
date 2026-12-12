package fshmn.kerkesat.client.gui;

import fshmn.kerkesat.client.rrjeti.LidhjaServerit;
import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;
import fshmn.kerkesat.common.modeli.KerkesaDetaje;
import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.modeli.Roli;
import fshmn.kerkesat.common.modeli.Statusi;
import fshmn.kerkesat.common.protokolli.Ngarkesat.MesazhIRi;
import fshmn.kerkesat.common.protokolli.Ngarkesat.NdryshimStatusi;
import fshmn.kerkesat.common.protokolli.Ngarkesat.Plotesimi;
import fshmn.kerkesat.common.protokolli.Veprimi;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;

/** Kërkesa e zgjedhur: detajet, veprimet që i lejon roli, dhe mesazhet. */
class PaneliDetajeve extends JPanel {
    private static final long serialVersionUID = 1L;

    private final transient LidhjaServerit lidhja;
    private final transient PerdoruesiInfo une;
    private final transient Consumer<String> shfaqStatusin;

    private final JPanel veprimet = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    private final JEditorPane pamja = new JEditorPane();
    private final JTextField mesazhi = new JTextField();
    private final JButton dergoMesazhin = new JButton("Dërgo");

    /** 0 kur nuk është zgjedhur asnjë kërkesë. */
    private long idAktual;

    PaneliDetajeve(LidhjaServerit lidhja, Consumer<String> shfaqStatusin) {
        super(new BorderLayout(0, 10));
        this.lidhja = lidhja;
        this.une = lidhja.perdoruesi();
        this.shfaqStatusin = shfaqStatusin;
        setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        pamja.setEditorKit(kompletiHtml());
        pamja.setEditable(false);
        pamja.setBackground(Color.WHITE);
        pamja.setBorder(BorderFactory.createEmptyBorder(4, 14, 10, 14));
        pamja.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED
                    && e.getDescription().startsWith(PamjaDetajeve.LIDHJA_DOKUMENTIT)) {
                shkarko(Long.parseLong(e.getDescription().substring(PamjaDetajeve.LIDHJA_DOKUMENTIT.length())));
            }
        });

        mesazhi.putClientProperty("JTextField.placeholderText", "Shkruaj një mesazh për këtë kërkesë…");
        mesazhi.addActionListener(e -> dergoMesazhin());
        dergoMesazhin.addActionListener(e -> dergoMesazhin());
        JPanel poshte = new JPanel(new BorderLayout(8, 0));
        poshte.add(mesazhi, BorderLayout.CENTER);
        poshte.add(dergoMesazhin, BorderLayout.EAST);

        add(veprimet, BorderLayout.NORTH);
        add(new JScrollPane(pamja), BorderLayout.CENTER);
        add(poshte, BorderLayout.SOUTH);
        pastro();
    }

    private static HTMLEditorKit kompletiHtml() {
        HTMLEditorKit kompleti = new HTMLEditorKit();
        StyleSheet stilet = new StyleSheet();
        stilet.addStyleSheet(kompleti.getStyleSheet());
        stilet.addRule("body { font-family: sans-serif; font-size: 13pt; color: #1D2939; }");
        stilet.addRule("h1 { font-size: 17pt; margin: 8px 0 0 0; }");
        stilet.addRule("h2 { font-size: 13pt; margin: 18px 0 6px 0; color: #1F3A5F; }");
        stilet.addRule("p { margin: 4px 0 4px 0; }");
        stilet.addRule("a { color: #175CD3; }");
        stilet.addRule(".zbehte { color: #667085; }");
        stilet.addRule(".ndarja { font-size: 5pt; margin: 4px 0 4px 0; }");
        kompleti.setStyleSheet(stilet);
        return kompleti;
    }

    // ------------------------------------------------------------------ shfaqja

    long idAktual() {
        return idAktual;
    }

    void pastro() {
        idAktual = 0;
        veprimet.removeAll();
        veprimet.revalidate();
        veprimet.repaint();
        vendosHtml("<html><body><p class='zbehte'><br>Zgjidh një kërkesë nga lista për t'i parë detajet."
                + "</p></body></html>");
        lejoMesazhet(false);
    }

    void hap(long id) {
        idAktual = id;
        Asinkron.prit(lidhja.dergo(Veprimi.MERR_DETAJET, id), rezultati -> {
            if (id == idAktual) {   // ndërkohë mund të jetë zgjedhur një kërkesë tjetër
                shfaq((KerkesaDetaje) rezultati);
            }
        }, shfaqStatusin);
    }

    void shfaq(KerkesaDetaje detajet) {
        vendosHtml(PamjaDetajeve.html(detajet));
        KerkesaPermbledhje kerkesa = detajet.permbledhje();
        veprimet.removeAll();
        shtoVeprimet(kerkesa);
        veprimet.revalidate();
        veprimet.repaint();
        lejoMesazhet(!kerkesa.statusi().eshtePerfundimtar());
    }

    private void vendosHtml(String html) {
        pamja.setText(html);
        ((HTMLDocument) pamja.getDocument()).setPreservesUnknownTags(false);
        pamja.setCaretPosition(0);
    }

    private void lejoMesazhet(boolean po) {
        mesazhi.setEnabled(po);
        dergoMesazhin.setEnabled(po);
    }

    // ------------------------------------------------------------------ veprimet sipas rolit dhe statusit

    private void shtoVeprimet(KerkesaPermbledhje k) {
        if (une.roli() == Roli.STUDENT && k.statusi() == Statusi.KERKON_PLOTESIM) {
            shtoButonin("Plotëso kërkesën…", Stili.KRYESORE, () -> new DialogTeksti(dritarja(), "Plotëso kërkesën #"
                    + k.id(), "Përgjigjja për administratën:", "Dërgo plotësimin", Stili.KRYESORE, true,
                    (teksti, dokumentet) -> lidhja.dergo(Veprimi.PLOTESO_KERKESEN,
                            new Plotesimi(k.id(), k.versioni(), teksti, dokumentet))).setVisible(true));
        }
        if (une.roli() == Roli.ADMINISTRATE) {
            if (k.statusi() == Statusi.PARAQITUR) {
                shtoButonin("Merr në shqyrtim", Stili.KRYESORE, () -> Asinkron.prit(
                        lidhja.dergo(Veprimi.MERR_NE_SHQYRTIM, new NdryshimStatusi(k.id(), k.versioni(), "")),
                        rezultati -> shfaqStatusin.accept("E morët në shqyrtim kërkesën #" + k.id() + "."),
                        this::shfaqGabimin));
            } else if (k.statusi() == Statusi.NE_SHQYRTIM && k.administratoriId() == une.id()) {
                shtoNdryshimStatusi("Dërgo te përgjegjësi…", Stili.KRYESORE, k, Veprimi.DERGO_TE_PERGJEGJESI,
                        "Rekomandimi për përgjegjësin:");
                shtoNdryshimStatusi("Kërko plotësim…", null, k, Veprimi.KERKO_PLOTESIM,
                        "Çfarë duhet të plotësojë studenti:");
            }
        }
        if (une.roli() == Roli.PERGJEGJES && k.statusi() == Statusi.TE_PERGJEGJESI) {
            shtoNdryshimStatusi("Aprovo…", Stili.NE_RREGULL, k, Veprimi.APROVO, "Arsyetimi i aprovimit:");
            shtoNdryshimStatusi("Refuzo…", Stili.GABIM, k, Veprimi.REFUZO, "Arsyetimi i refuzimit:");
        }
    }

    /**
     * Versioni ruhet në çastin kur shfaqet butoni. Nëse dikush tjetër vendos ndërsa dialogu është i hapur,
     * serveri e refuzon veprimin me KONFLIKT.
     */
    private void shtoNdryshimStatusi(String butoni, Color ngjyra, KerkesaPermbledhje k, Veprimi veprimi,
                                     String pyetja) {
        Color eDialogut = ngjyra == null ? Stili.KRYESORE : ngjyra;
        String emri = butoni.replace("…", "");
        shtoButonin(butoni, ngjyra, () -> new DialogTeksti(dritarja(), emri + " – kërkesa #" + k.id(), pyetja, emri,
                eDialogut, false, (teksti, dokumentet) -> lidhja.dergo(veprimi,
                        new NdryshimStatusi(k.id(), k.versioni(), teksti))).setVisible(true));
    }

    private void shtoButonin(String teksti, Color ngjyra, Runnable veprimi) {
        JButton butoni = new JButton(teksti);
        if (ngjyra != null) {
            butoni.setBackground(ngjyra);
            butoni.setForeground(Color.WHITE);
        }
        butoni.addActionListener(e -> veprimi.run());
        veprimet.add(butoni);
    }

    private void dergoMesazhin() {
        String teksti = mesazhi.getText().trim();
        if (teksti.isEmpty() || idAktual == 0) {
            return;
        }
        dergoMesazhin.setEnabled(false);
        Asinkron.prit(lidhja.dergo(Veprimi.DERGO_MESAZH, new MesazhIRi(idAktual, teksti)), rezultati -> {
            mesazhi.setText("");
            dergoMesazhin.setEnabled(mesazhi.isEnabled());
        }, gabimi -> {
            dergoMesazhin.setEnabled(mesazhi.isEnabled());
            shfaqGabimin(gabimi);
        });
    }

    // ------------------------------------------------------------------ shkarkimi

    private void shkarko(long dokumentiId) {
        shfaqStatusin.accept("Po shkarkohet dokumenti…");
        Asinkron.prit(lidhja.dergo(Veprimi.SHKARKO_DOKUMENT, dokumentiId),
                rezultati -> ruajNeDisk((DokumentMePermbajtje) rezultati), this::shfaqGabimin);
    }

    private void ruajNeDisk(DokumentMePermbajtje dokumenti) {
        JFileChooser zgjedhesi = new JFileChooser();
        zgjedhesi.setSelectedFile(new File(zgjedhesi.getCurrentDirectory(), dokumenti.emri()));
        if (zgjedhesi.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            shfaqStatusin.accept("Shkarkimi u anulua.");
            return;
        }
        File skedari = zgjedhesi.getSelectedFile();
        if (skedari.exists() && JOptionPane.showConfirmDialog(this,
                "Skedari " + skedari.getName() + " ekziston. Ta zëvendësoj?", "Skedari ekziston",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        Asinkron.prit(CompletableFuture.runAsync(() -> {
            try {
                Files.write(skedari.toPath(), dokumenti.permbajtja());
            } catch (IOException e) {
                throw new UncheckedIOException("Dokumenti nuk u ruajt: " + e.getMessage(), e);
            }
        }), rezultati -> shfaqStatusin.accept("Dokumenti u ruajt: " + skedari.getPath()), this::shfaqGabimin);
    }

    private java.awt.Window dritarja() {
        return SwingUtilities.getWindowAncestor(this);
    }

    private void shfaqGabimin(String teksti) {
        JOptionPane.showMessageDialog(this, "Veprimi nuk u krye.\n" + teksti, "Veprimi nuk u krye",
                JOptionPane.WARNING_MESSAGE);
    }
}
