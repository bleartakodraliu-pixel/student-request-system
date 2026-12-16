package fshmn.kerkesat.client.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

import fshmn.kerkesat.client.rrjeti.DegjuesiLidhjes;
import fshmn.kerkesat.client.rrjeti.LidhjaServerit;
import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.Njoftimi;
import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.modeli.Roli;
import fshmn.kerkesat.common.modeli.Statusi;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.common.protokolli.Veprimi;

/** Dritarja pas kyçjes: lista e kërkesave majtas, kërkesa e zgjedhur djathtas. */
//DritarjaKryesore është dritarja që hapet pasi përdoruesi kyçet me sukses. Ajo paraqet listën e kërkesave në anën e majtë dhe detajet
//  e kërkesës së zgjedhur në anën e djathtë. Funksionet që shfaqen varen nga roli i përdoruesit.
class DritarjaKryesore extends JFrame implements DegjuesiLidhjes {
    private static final long serialVersionUID = 1L;

    private static final String TE_GJITHA = "Të gjitha statuset";

    private final transient LidhjaServerit lidhja;
    private final transient PerdoruesiInfo une;
    private final String host;
    private final int porti;

    private final ModeliKerkesave modeli = new ModeliKerkesave();
    private final JTable tabela = new JTable(modeli);
    private final transient TableRowSorter<ModeliKerkesave> renditesi = new TableRowSorter<>(modeli);
    private final JComboBox<Object> filtriStatusit = new JComboBox<>();
    private final JTextField kerkimi = new JTextField(14);
    private final PaneliDetajeve detajet;

    private final JButton butoniNjoftimeve = new JButton("Njoftimet");
    private final JLabel gjendjaLidhjes = new JLabel();
    private final JLabel shiritiStatusit = new JLabel(" ");
    private final transient List<Njoftimi> njoftimet = new ArrayList<>();

    DritarjaKryesore(LidhjaServerit lidhja, String host, int porti) {
        super("Kërkesat e Studentëve – " + lidhja.perdoruesi().emriPlote());
        this.lidhja = lidhja;
        this.une = lidhja.perdoruesi();
        this.host = host;
        this.porti = porti;
        this.detajet = new PaneliDetajeve(lidhja, this::shfaqStatusin);

        pergatitTabelen();
        JSplitPane ndarja = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, paneliListes(), detajet);
        ndarja.setResizeWeight(0.45);
        ndarja.setDividerLocation(620);
        ndarja.setBorder(null);

        shiritiStatusit.setBorder(BorderFactory.createEmptyBorder(6, 14, 8, 14));
        shiritiStatusit.setForeground(Stili.TEKST_I_ZBEHTE);

        JPanel permbajtja = new JPanel(new BorderLayout());
        permbajtja.add(koka(), BorderLayout.NORTH);
        permbajtja.add(ndarja, BorderLayout.CENTER);
        permbajtja.add(shiritiStatusit, BorderLayout.SOUTH);
        setContentPane(permbajtja);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                lidhja.close();
            }
        });
        setSize(new Dimension(1240, 760));
        setMinimumSize(new Dimension(900, 520));
        setLocationByPlatform(true);

        shfaqGjendjen(true);
        lidhja.nis(this);
        rifresko();
    }

    // ------------------------------------------------------------------ ndërtimi i pamjes

    private JPanel koka() {
        JLabel emri = new JLabel(une.emriPlote());
        emri.setFont(emri.getFont().deriveFont(Font.BOLD, 16f));
        emri.setForeground(Color.WHITE);
        JLabel roli = new JLabel(une.roli().etiketa());
        roli.setForeground(new Color(0xC7D3E3));

        JPanel majtas = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        majtas.setOpaque(false);
        majtas.add(emri);
        majtas.add(roli);

        JButton dil = new JButton("Dil");
        dil.addActionListener(e -> {
            dispose();
            new DritarjaHyrjes(host, porti).setVisible(true);
        });
        butoniNjoftimeve.addActionListener(e -> hapNjoftimet());

        JPanel djathtas = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        djathtas.setOpaque(false);
        djathtas.add(gjendjaLidhjes);
        djathtas.add(butoniNjoftimeve);
        djathtas.add(dil);

        JPanel koka = new JPanel(new BorderLayout());
        koka.setBackground(Stili.KRYESORE);
        koka.setBorder(BorderFactory.createEmptyBorder(10, 4, 10, 4));
        koka.add(majtas, BorderLayout.WEST);
        koka.add(djathtas, BorderLayout.EAST);
        return koka;
    }

    private JPanel paneliListes() {
        filtriStatusit.addItem(TE_GJITHA);
        for (Statusi statusi : Statusi.values()) {
            filtriStatusit.addItem(statusi);
        }
        filtriStatusit.setRenderer(new javax.swing.DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> lista, Object vlera, int i,
                                                          boolean zgjedhur, boolean fokus) {
                Object teksti = vlera instanceof Statusi statusi ? statusi.etiketa() : vlera;
                return super.getListCellRendererComponent(lista, teksti, i, zgjedhur, fokus);
            }
        });
        filtriStatusit.addActionListener(e -> filtro());
        kerkimi.putClientProperty("JTextField.placeholderText", "Kërko…");
        kerkimi.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filtro();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filtro();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filtro();
            }
        });

        JPanel filtrat = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        filtrat.add(filtriStatusit);
        filtrat.add(javax.swing.Box.createHorizontalStrut(8));
        filtrat.add(kerkimi);

        JPanel lart = new JPanel(new BorderLayout());
        lart.add(filtrat, BorderLayout.WEST);
        if (une.roli() == Roli.STUDENT) {
            JButton eRe = new JButton("Kërkesë e re");
            eRe.setBackground(Stili.KRYESORE);
            eRe.setForeground(Color.WHITE);
            eRe.addActionListener(e -> new DialogKerkeseERe(this, lidhja).setVisible(true));
            lart.add(eRe, BorderLayout.EAST);
        }

        JPanel paneli = new JPanel(new BorderLayout(0, 10));
        paneli.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 4));
        paneli.add(lart, BorderLayout.NORTH);
        paneli.add(new JScrollPane(tabela), BorderLayout.CENTER);
        return paneli;
    }

    private void pergatitTabelen() {
        tabela.setRowHeight(30);
        tabela.setShowVerticalLines(false);
        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.setRowSorter(renditesi);
        renditesi.setSortsOnUpdates(true);   // filtri rivlerësohet kur një status ndryshon në kohë reale
        tabela.getColumnModel().getColumn(0).setMaxWidth(50);
        int[] gjeresite = {40, 185, 130, 115, 125};
        for (int i = 0; i < gjeresite.length; i++) {
            tabela.getColumnModel().getColumn(i).setPreferredWidth(gjeresite[i]);
        }
        tabela.setDefaultRenderer(Statusi.class, new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable t, Object vlera, boolean zgjedhur, boolean fokus,
                                                           int rreshti, int kolona) {
                Statusi statusi = (Statusi) vlera;
                super.getTableCellRendererComponent(t, "● " + statusi.etiketa(), zgjedhur, false, rreshti, kolona);
                setForeground(zgjedhur ? t.getSelectionForeground() : Stili.ngjyra(statusi));
                return this;
            }
        });
        if (une.roli() == Roli.STUDENT) {
            tabela.removeColumn(tabela.getColumnModel().getColumn(2));   // studenti i sheh vetëm të vetat
        }
        tabela.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                zgjedhjaNdryshoi();
            }
        });
    }

    // ------------------------------------------------------------------ zgjedhja dhe filtrimi

    private void zgjedhjaNdryshoi() {
        int rreshti = tabela.getSelectedRow();
        if (rreshti < 0) {
            detajet.pastro();
            return;
        }
        long id = modeli.merr(tabela.convertRowIndexToModel(rreshti)).id();
        if (id != detajet.idAktual()) {
            detajet.hap(id);
        }
    }

    private void filtro() {
        Object statusi = filtriStatusit.getSelectedItem();
        String fjala = kerkimi.getText().trim().toLowerCase(Locale.ROOT);
        renditesi.setRowFilter(new RowFilter<ModeliKerkesave, Integer>() {
            @Override
            public boolean include(Entry<? extends ModeliKerkesave, ? extends Integer> rreshti) {
                KerkesaPermbledhje k = modeli.merr(rreshti.getIdentifier());
                boolean meStatus = TE_GJITHA.equals(statusi) || k.statusi() == statusi;
                String teksti = (k.id() + " " + k.lloji().etiketa() + " " + k.studentiEmri()).toLowerCase(Locale.ROOT);
                return meStatus && teksti.contains(fjala);
            }
        });
    }

    private void zgjidh(long id) {
        int i = modeli.indeksi(id);
        if (i < 0) {
            return;
        }
        if (tabela.convertRowIndexToView(i) < 0) {   // kërkesa është fshehur nga filtri
            filtriStatusit.setSelectedItem(TE_GJITHA);
            kerkimi.setText("");
        }
        int rreshti = tabela.convertRowIndexToView(i);
        tabela.setRowSelectionInterval(rreshti, rreshti);
        tabela.scrollRectToVisible(tabela.getCellRect(rreshti, 0, true));
    }

    // ------------------------------------------------------------------ të dhënat nga serveri

    //Marrja e të dhënave nga serveri, Kjo metodë kërkon nga serveri listën e kërkesave dhe njoftimet.
    private void rifresko() {
        long iZgjedhur = detajet.idAktual();
        //Asinkron.prit() përdoret për t'i përpunuar rezultatet në mënyrë asinkrone, pa bllokuar ndërfaqen grafike.
        Asinkron.prit(lidhja.dergo(Veprimi.LISTO_KERKESAT, null), rezultati -> {
            modeli.vendos(((List<?>) rezultati).stream().map(KerkesaPermbledhje.class::cast).toList());
            if (iZgjedhur != 0) {
                zgjidh(iZgjedhur);
            }
        }, this::shfaqStatusin);
        Asinkron.prit(lidhja.dergo(Veprimi.LISTO_NJOFTIMET, null), rezultati -> {
            njoftimet.clear();
            ((List<?>) rezultati).forEach(n -> njoftimet.add((Njoftimi) n));
            shfaqNumrinENjoftimeve();
        }, this::shfaqStatusin);
    }

    /** Thirret nga thread-i i rrjetit. */
    //perditsimi ne kohh reale
    @Override
    public void ngjarje(PushEvent ngjarja) {
        SwingUtilities.invokeLater(() -> {
            if (ngjarja.teDhenat() instanceof KerkesaPermbledhje kerkesa) {
                modeli.perditeso(kerkesa);
                if (kerkesa.id() == detajet.idAktual()) {
                    detajet.hap(kerkesa.id());
                }
            } else if (ngjarja.teDhenat() instanceof Njoftimi njoftimi) {
                njoftimet.add(0, njoftimi);
                shfaqNumrinENjoftimeve();
                shfaqStatusin(njoftimi.teksti());
            }
        });
    }

    @Override
    public void uShkeput() {
        SwingUtilities.invokeLater(() -> shfaqGjendjen(false));
    }

    @Override
    public void uRilidh() {
        SwingUtilities.invokeLater(() -> {
            shfaqGjendjen(true);
            shfaqStatusin("Lidhja me serverin u rikthye.");
            rifresko();
        });
    }

    // ------------------------------------------------------------------ njoftimet dhe statusi

    private void hapNjoftimet() {
        DialogNjoftimet dialogu = new DialogNjoftimet(this, njoftimet, this::zgjidh);
        if (!njoftimet.isEmpty()) {
            long iFundit = njoftimet.get(0).id();
            Asinkron.prit(lidhja.dergo(Veprimi.SHENO_NJOFTIMET_LEXUAR, iFundit), rezultati -> {
                njoftimet.replaceAll(n -> n.id() > iFundit
                        ? n : new Njoftimi(n.id(), n.kerkesaId(), n.teksti(), n.koha(), true));
                shfaqNumrinENjoftimeve();
            }, this::shfaqStatusin);
        }
        dialogu.setVisible(true);
    }

    private void shfaqNumrinENjoftimeve() {
        long teReja = njoftimet.stream().filter(n -> !n.lexuar()).count();
        butoniNjoftimeve.setText(teReja == 0 ? "Njoftimet" : "Njoftimet (" + teReja + ")");
        butoniNjoftimeve.setFont(butoniNjoftimeve.getFont().deriveFont(teReja == 0 ? Font.PLAIN : Font.BOLD));
    }

    private void shfaqGjendjen(boolean lidhur) {
        gjendjaLidhjes.setText(lidhur ? "● I lidhur" : "● Pa lidhje – po provohet rilidhja…");
        gjendjaLidhjes.setForeground(lidhur ? new Color(0x75E0A7) : new Color(0xFDA29B));
    }

    private void shfaqStatusin(String teksti) {
        shiritiStatusit.setText(teksti.replace('\n', ' '));
    }
}
