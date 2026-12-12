package fshmn.kerkesat.client.gui;

import fshmn.kerkesat.common.modeli.Njoftimi;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.LongConsumer;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

/** Njoftimet e përdoruesit; klikimi e hap kërkesën përkatëse. */
class DialogNjoftimet extends JDialog {
    private static final long serialVersionUID = 1L;

    DialogNjoftimet(Window prindi, List<Njoftimi> njoftimet, LongConsumer hapKerkesen) {
        super(prindi, "Njoftimet", ModalityType.DOCUMENT_MODAL);
        JList<Njoftimi> lista = new JList<>(njoftimet.toArray(Njoftimi[]::new));
        lista.setCellRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> l, Object vlera, int i, boolean zgjedhur,
                                                          boolean fokus) {
                Njoftimi n = (Njoftimi) vlera;
                String teksti = PamjaDetajeve.pastro(n.teksti());
                super.getListCellRendererComponent(l, "<html><div width='420'>"
                        + (n.lexuar() ? teksti : "<b>" + teksti + "</b>") + "<br><font color='#667085'>"
                        + Stili.koha(n.koha()) + "</font></div></html>", i, zgjedhur, fokus);
                setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
                return this;
            }
        });
        lista.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                Njoftimi n = lista.getSelectedValue();
                if (n != null) {
                    dispose();
                    hapKerkesen.accept(n.kerkesaId());
                }
            }
        });

        JPanel paneli = new JPanel(new BorderLayout());
        paneli.add(njoftimet.isEmpty()
                ? new JLabel("Nuk ka njoftime.", JLabel.CENTER) : new JScrollPane(lista), BorderLayout.CENTER);
        setContentPane(paneli);
        setSize(new Dimension(500, 420));
        setLocationRelativeTo(prindi);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }
}
