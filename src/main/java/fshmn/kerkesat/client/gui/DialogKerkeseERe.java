package fshmn.kerkesat.client.gui;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import javax.swing.SpinnerNumberModel;

import fshmn.kerkesat.client.rrjeti.LidhjaServerit;
import fshmn.kerkesat.common.modeli.FushaFormularit;
import fshmn.kerkesat.common.modeli.LlojiKerkeses;
import fshmn.kerkesat.common.protokolli.Ngarkesat.KerkeseERe;
import fshmn.kerkesat.common.protokolli.Veprimi;

/** Formulari i kërkesës së re. Fushat ndryshojnë sipas llojit të zgjedhur. */
//DialogKerkeseERe është dritarja që i mundëson studentit të paraqesë një kërkesë të re në sistem. Formulari ndryshon automatikisht varësisht nga lloji i kërkesës që zgjedh studenti.
//  Gjithashtu, mundëson plotësimin e fushave, shkrimin e përshkrimit dhe bashkëngjitjen e dokumenteve.
class DialogKerkeseERe extends DialogDergimi {
    private static final long serialVersionUID = 1L;

    private final transient LidhjaServerit lidhja;
    /** I njëjti për çdo provë të këtij formulari: serveri e njeh ridërgimin pas një shkëputjeje. */
    private final UUID kodi = UUID.randomUUID();//Krijon një identifikues unik për kërkesën.

    private final JComboBox<LlojiKerkeses> lloji = new JComboBox<>(LlojiKerkeses.values());
    private final JPanel formulari = new JPanel(new GridBagLayout());
    private final JTextArea pershkrimi = fushaTekstit(5);
    private final PaneliDokumenteve dokumentet = new PaneliDokumenteve();
    private final transient Map<String, Supplier<String>> vlerat = new LinkedHashMap<>();

    DialogKerkeseERe(Window prindi, LidhjaServerit lidhja) {
        super(prindi, "Kërkesë e re", "Paraqit kërkesën", Stili.KRYESORE);
        this.lidhja = lidhja;
        lloji.addActionListener(e -> ndertoFormularin());
        ndertoFormularin();
    }

    void zgjidhLlojin(LlojiKerkeses iRi) {
        lloji.setSelectedItem(iRi);
    }

    PaneliDokumenteve dokumentet() {
        return dokumentet;
    }

    private void ndertoFormularin() {
        LlojiKerkeses zgjedhur = (LlojiKerkeses) lloji.getSelectedItem();
        formulari.removeAll();
        vlerat.clear();

        int rreshti = 0;
        shto(rreshti++, "Lloji i kërkesës", lloji);
        for (FushaFormularit fusha : zgjedhur.fushat()) {
            shto(rreshti++, fusha.etiketa(), krijoFushen(fusha));
        }
        shto(rreshti++, "Përshkrimi", meRrotullim(pershkrimi));
        shto(rreshti, zgjedhur.kerkonDokument() ? "Dokumentet (së paku një)" : "Dokumentet (opsionale)", dokumentet);
        nderto(formulari);
    }

    private JComponent krijoFushen(FushaFormularit fusha) {
        switch (fusha.tipi()) {
            case NUMER -> {
                JSpinner numri = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
                vlerat.put(fusha.celesi(), () -> numri.getValue().toString());
                return numri;
            }
            case DATE -> {
                JSpinner data = new JSpinner(new SpinnerDateModel());
                data.setEditor(new JSpinner.DateEditor(data, "dd.MM.yyyy"));
                vlerat.put(fusha.celesi(), () -> LocalDate
                        .ofInstant(((Date) data.getValue()).toInstant(), ZoneId.systemDefault()).toString());
                return data;
            }
            case ZGJEDHJE -> {
                JComboBox<String> opsionet = new JComboBox<>(fusha.opsionet().toArray(String[]::new));
                vlerat.put(fusha.celesi(), () -> (String) opsionet.getSelectedItem());
                return opsionet;
            }
            default -> {
                JTextField teksti = new JTextField();
                vlerat.put(fusha.celesi(), () -> teksti.getText().trim());
                return teksti;
            }
        }
    }

    private void shto(int rreshti, String etiketa, JComponent komponenti) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = rreshti;
        g.anchor = GridBagConstraints.NORTHWEST;
        g.insets = new Insets(6, 0, 6, 16);
        formulari.add(new JLabel(etiketa), g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(4, 0, 4, 0);
        formulari.add(komponenti, g);
    }

    @Override
    CompletableFuture<Serializable> dergo() {
        LlojiKerkeses zgjedhur = (LlojiKerkeses) lloji.getSelectedItem();
        Map<String, String> fushat = new LinkedHashMap<>();
        vlerat.forEach((celesi, vlera) -> fushat.put(celesi, vlera.get()));
        String teksti = pershkrimi.getText().trim();
        return dokumentet.lexo().thenCompose(skedaret -> lidhja.dergo(Veprimi.PARAQIT_KERKESE,
                new KerkeseERe(kodi, zgjedhur, fushat, teksti, skedaret)));
    }
}
