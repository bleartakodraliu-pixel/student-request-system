package fshmn.kerkesat.client.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.filechooser.FileNameExtensionFilter;

import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;
import fshmn.kerkesat.common.protokolli.Protokolli;

/** Zgjedhja e dokumenteve që do t'i bashkëngjiten kërkesës . */
class PaneliDokumenteve extends JPanel {
    private static final long serialVersionUID = 1L;

    private final DefaultListModel<File> skedaret = new DefaultListModel<>();

    PaneliDokumenteve() {
        super(new BorderLayout(0, 6));
        JList<File> lista = new JList<>(skedaret);
        lista.setCellRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> l, Object vlera, int i, boolean zgjedhur,
                                                                   boolean fokus) {
                File skedari = (File) vlera;
                String teksti = " " + skedari.getName() + "  (" + Stili.madhesia(skedari.length()) + ")";
                return super.getListCellRendererComponent(l, teksti, i, zgjedhur, fokus);
            }
        });

        JButton shto = new JButton("Shto dokument…");
        JButton hiq = new JButton("Hiq");
        hiq.setEnabled(false);
        shto.addActionListener(e -> zgjidh());
        hiq.addActionListener(e -> lista.getSelectedValuesList().forEach(skedaret::removeElement));
        lista.addListSelectionListener(e -> hiq.setEnabled(!lista.isSelectionEmpty()));

        JPanel butonat = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        butonat.add(shto);
        butonat.add(javax.swing.Box.createHorizontalStrut(8));
        butonat.add(hiq);

        JScrollPane rrotullimi = new JScrollPane(lista);
        rrotullimi.setPreferredSize(new Dimension(420, 70));
        add(rrotullimi, BorderLayout.CENTER);
        add(butonat, BorderLayout.SOUTH);
    }

    private void zgjidh() {
        JFileChooser zgjedhesi = new JFileChooser();
        zgjedhesi.setMultiSelectionEnabled(true);
        zgjedhesi.setAcceptAllFileFilterUsed(false);
        zgjedhesi.setFileFilter(new FileNameExtensionFilter("PDF, PNG, JPG, DOCX", "pdf", "png", "jpg", "jpeg", "docx"));
        if (zgjedhesi.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        for (File skedari : zgjedhesi.getSelectedFiles()) {
            if (skedari.length() > Protokolli.MAX_DOKUMENTI) {
                JOptionPane.showMessageDialog(this, "Dokumenti " + skedari.getName() + " është më i madh se 5 MB.",
                        "Dokument shumë i madh", JOptionPane.WARNING_MESSAGE);
            } else if (!skedaret.contains(skedari)) {
                shto(skedari);
            }
        }
    }

    void shto(File skedari) {
        skedaret.addElement(skedari);
    }

    /** Leximi nga disku bëhet në sfond. */
    CompletableFuture<List<DokumentMePermbajtje>> lexo() {
        List<File> teZgjedhurit = java.util.Collections.list(skedaret.elements());
        return CompletableFuture.supplyAsync(() -> {
            List<DokumentMePermbajtje> dokumentet = new ArrayList<>();
            for (File skedari : teZgjedhurit) {
                try {
                    dokumentet.add(new DokumentMePermbajtje(skedari.getName(), Files.readAllBytes(skedari.toPath())));
                } catch (IOException e) {
                    throw new UncheckedIOException("Dokumenti " + skedari.getName() + " nuk mund të lexohet", e);
                }
            }
            return dokumentet;
        });
    }
}
