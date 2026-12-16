package fshmn.kerkesat.client.gui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

import fshmn.kerkesat.client.rrjeti.LidhjaServerit;

/** Kyçja: username, fjalëkalimi dhe adresa e serverit. */
class DritarjaHyrjes extends JFrame {
    private static final long serialVersionUID = 1L;

    private final JTextField username = new JTextField(22);
    private final JPasswordField fjalekalimi = new JPasswordField(22);
    private final JTextField host = new JTextField(14);
    private final JTextField porti = new JTextField(5);
    private final JButton kycu = new JButton("Kyçu");
    private final JLabel mesazhi = new JLabel(" ");

    DritarjaHyrjes(String hosti, int portiIServerit) {
        super("Kërkesat e Studentëve – Kyçja");
        host.setText(hosti);
        porti.setText(String.valueOf(portiIServerit));

        JLabel titulli = new JLabel("Kërkesat e Studentëve");
        titulli.setFont(titulli.getFont().deriveFont(Font.BOLD, 22f));
        titulli.setForeground(Stili.KRYESORE);
        JLabel nentitulli = new JLabel("Paraqitja dhe shqyrtimi online i kërkesave administrative");
        nentitulli.setForeground(Stili.TEKST_I_ZBEHTE);
        kycu.setBackground(Stili.KRYESORE);
        kycu.setForeground(Color.WHITE);

        JPanel serveri = new JPanel(new GridBagLayout());
        GridBagConstraints s = new GridBagConstraints();
        s.fill = GridBagConstraints.HORIZONTAL;
        s.weightx = 1;
        serveri.add(host, s);
        s.weightx = 0;
        s.insets = new Insets(0, 8, 0, 0);
        serveri.add(porti, s);

        JPanel paneli = new JPanel(new GridBagLayout());
        paneli.setBorder(BorderFactory.createEmptyBorder(28, 32, 20, 32));
        shto(paneli, 0, titulli, 0);
        shto(paneli, 1, nentitulli, 4);
        shto(paneli, 2, new JLabel("Përdoruesi"), 24);
        shto(paneli, 3, username, 4);
        shto(paneli, 4, new JLabel("Fjalëkalimi"), 12);
        shto(paneli, 5, fjalekalimi, 4);
        shto(paneli, 6, new JLabel("Serveri dhe porti"), 12);
        shto(paneli, 7, serveri, 4);
        shto(paneli, 8, kycu, 20);
        shto(paneli, 9, mesazhi, 10);

        mesazhi.setForeground(Stili.GABIM);
        mesazhi.setPreferredSize(new Dimension(380, 50));
        kycu.addActionListener(e -> kycu());
        getRootPane().setDefaultButton(kycu);

        setContentPane(paneli);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);
        pack();
        setLocationByPlatform(true);
    }

    private static void shto(JPanel paneli, int rreshti, JComponent komponenti, int hapesiraLart) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = rreshti;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(hapesiraLart, 0, 0, 0);
        paneli.add(komponenti, g);
    }

    private void kycu() {
        int portiINumrit;
        try {
            portiINumrit = Integer.parseInt(porti.getText().trim());
        } catch (NumberFormatException e) {
            shfaqGabimin("Porti duhet të jetë numër.");
            return;
        }
        String hosti = host.getText().trim();
        String emri = username.getText().trim();
        String fjala = new String(fjalekalimi.getPassword());
        kycu.setEnabled(false);
        mesazhi.setForeground(Stili.TEKST_I_ZBEHTE);
        mesazhi.setText("Po lidhet…");

        // Lidhja bllokohet derisa të përgjigjet serveri, prandaj bëhet jashtë thread-it të GUI-së.
        //SwingWorker përdoret për të kryer operacione që zgjasin në një thread tjetër, pa bllokuar ndërfaqen grafike.
        new SwingWorker<LidhjaServerit, Void>() {
            @Override
            protected LidhjaServerit doInBackground() throws Exception {
                return new LidhjaServerit(hosti, portiINumrit, emri, fjala);
            }

            @Override
            protected void done() {
                kycu.setEnabled(true);
                try {
                    LidhjaServerit lidhja = get();
                    dispose();
                    new DritarjaKryesore(lidhja, hosti, portiINumrit).setVisible(true);
                } catch (ExecutionException e) {
                    shfaqGabimin(e.getCause() instanceof java.net.ConnectException
                            ? "Serveri nuk u gjet në " + hosti + ":" + portiINumrit + ". A është i nisur?"
                            : Asinkron.mesazhi(e.getCause()));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void shfaqGabimin(String teksti) {
        mesazhi.setForeground(Stili.GABIM);
        mesazhi.setText("<html>" + PamjaDetajeve.pastro(teksti) + "</html>");
    }
}
