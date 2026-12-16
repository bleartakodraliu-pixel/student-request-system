package fshmn.kerkesat.client.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.swing.table.AbstractTableModel;

import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.Statusi;

/** Lista e kërkesave në tabelë. Preket vetëm nga Event Dispatch Thread. */
//ModeliKerkesave është klasa që menaxhon të dhënat që shfaqen në tabelën JTable.
//  Ajo ruan listën e kërkesave dhe i tregon tabelës se kur janë shtuar, ndryshuar ose zëvendësuar të dhënat.
class ModeliKerkesave extends AbstractTableModel {
    private static final long serialVersionUID = 1L;

    static final int KOLONA_STATUSI = 3;
    private static final String[] KOLONAT = {"Nr.", "Lloji", "Studenti", "Statusi", "Ndryshuar"};

    private final transient List<KerkesaPermbledhje> kerkesat = new ArrayList<>();

    /**
     * E zëvendëson listën. Një ngjarje mund të ketë arritur para kësaj liste, prandaj kur versioni që e
     * kemi është më i ri se ai në listë, ruhet i yni.
     */
    void vendos(List<KerkesaPermbledhje> teRejat) {
        List<KerkesaPermbledhje> teVjetrat = new ArrayList<>(kerkesat);
        kerkesat.clear();
        kerkesat.addAll(teRejat);
        for (KerkesaPermbledhje eVjeter : teVjetrat) {
            int i = indeksi(eVjeter.id());
            if (i >= 0 && eVjeter.versioni() > kerkesat.get(i).versioni()) {
                kerkesat.set(i, eVjeter);
            }
        }
        fireTableDataChanged();
    }

    void perditeso(KerkesaPermbledhje kerkesa) {
        int i = indeksi(kerkesa.id());
        if (i < 0) {
            kerkesat.add(kerkesa);
            kerkesat.sort(Comparator.comparingLong(KerkesaPermbledhje::id).reversed());
            int vendi = indeksi(kerkesa.id());
            fireTableRowsInserted(vendi, vendi);
        } else if (kerkesa.versioni() >= kerkesat.get(i).versioni()) {
            kerkesat.set(i, kerkesa);
            fireTableRowsUpdated(i, i);
        }
    }

    KerkesaPermbledhje merr(int rreshti) {
        return kerkesat.get(rreshti);
    }

    int indeksi(long id) {
        for (int i = 0; i < kerkesat.size(); i++) {
            if (kerkesat.get(i).id() == id) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public int getRowCount() {
        return kerkesat.size();
    }

    @Override
    public int getColumnCount() {
        return KOLONAT.length;
    }

    @Override
    public String getColumnName(int kolona) {
        return KOLONAT[kolona];
    }

    @Override
    public Class<?> getColumnClass(int kolona) {
        return switch (kolona) {
            case 0 -> Long.class;
            case KOLONA_STATUSI -> Statusi.class;
            default -> String.class;
        };
    }

    @Override
    public Object getValueAt(int rreshti, int kolona) {
        KerkesaPermbledhje k = kerkesat.get(rreshti);
        return switch (kolona) {
            case 0 -> k.id();
            case 1 -> k.lloji().etiketa();
            case 2 -> k.studentiEmri();
            case KOLONA_STATUSI -> k.statusi();
            default -> Stili.koha(k.ndryshuar());
        };
    }
}
