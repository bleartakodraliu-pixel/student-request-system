package fshmn.kerkesat.client.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.io.Serializable;
import java.util.concurrent.CompletableFuture;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;

/**
 * Bazë për dialogët që dërgojnë diçka në server. Dialogu mbyllet vetëm kur serveri e konfirmon;
 * në rast gabimi mbetet hapur, që përdoruesi të mos e humbë atë që ka shkruar.
 * //Për shembull, klasa DialogKerkeseERe që e kemi analizuar më herët e trashëgon këtë klasë.

Qëllimi kryesor është që dialogu të mos mbyllet derisa serveri ta konfirmojë me sukses dërgimin.
 Nëse ndodh ndonjë gabim, dialogu mbetet i hapur dhe përdoruesi nuk i humb të dhënat që ka shkruar.
 */
abstract class DialogDergimi extends JDialog {
    private static final long serialVersionUID = 1L;

    private final JButton dergo;
    private final JButton anulo = new JButton("Anulo");
    private final JLabel mesazhi = new JLabel(" ");

    DialogDergimi(Window prindi, String titulli, String butoni, Color ngjyra) {
        super(prindi, titulli, ModalityType.DOCUMENT_MODAL);
        dergo = new JButton(butoni);
        dergo.setBackground(ngjyra);
        dergo.setForeground(Color.WHITE);
        dergo.addActionListener(e -> nisDergimin());
        anulo.addActionListener(e -> dispose());
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    /** Thirret kur shtypet butoni. Rezultati përfundon kur serveri të jetë përgjigjur. */
    abstract CompletableFuture<Serializable> dergo();

    final void nderto(JComponent permbajtja) {
        mesazhi.setForeground(Stili.GABIM);
        mesazhi.setPreferredSize(new Dimension(440, 38));

        JPanel butonat = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        butonat.add(anulo);
        butonat.add(dergo);

        JPanel poshte = new JPanel(new BorderLayout(0, 4));
        poshte.add(mesazhi, BorderLayout.NORTH);
        poshte.add(butonat, BorderLayout.SOUTH);

        JPanel paneli = new JPanel(new BorderLayout(0, 12));
        paneli.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        paneli.add(permbajtja, BorderLayout.CENTER);
        paneli.add(poshte, BorderLayout.SOUTH);
        setContentPane(paneli);
        pack();
        setLocationRelativeTo(getOwner());
    }

    private void nisDergimin() {
        dergo.setEnabled(false);
        mesazhi.setForeground(Stili.TEKST_I_ZBEHTE);
        mesazhi.setText("Po dërgohet…");
        Asinkron.prit(dergo(), rezultati -> dispose(), gabimi -> {
            dergo.setEnabled(true);
            mesazhi.setForeground(Stili.GABIM);
            mesazhi.setText("<html>" + PamjaDetajeve.pastro(gabimi) + "</html>");
        });
    }

    static JTextArea fushaTekstit(int rreshtat) {
        JTextArea fusha = new JTextArea(rreshtat, 38);
        fusha.setLineWrap(true);
        fusha.setWrapStyleWord(true);
        fusha.setMargin(new java.awt.Insets(6, 8, 6, 8));
        return fusha;
    }

    static JScrollPane meRrotullim(JTextArea fusha) {
        return new JScrollPane(fusha, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    }
}
