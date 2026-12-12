package fshmn.kerkesat.client.gui;

import com.formdev.flatlaf.FlatLightLaf;

import fshmn.kerkesat.common.protokolli.Protokolli;

import java.util.Map;

import javax.swing.SwingUtilities;

/** Pika e nisjes së klientit. Argumentet (opsionale): hosti dhe porti i serverit. */
public final class ClientMain {

    private ClientMain() {
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int porti = args.length > 1 ? Integer.parseInt(args[1]) : Protokolli.PORTI;
        SwingUtilities.invokeLater(() -> {
            vendosPamjen();
            new DritarjaHyrjes(host, porti).setVisible(true);
        });
    }

    static void vendosPamjen() {
        FlatLightLaf.setGlobalExtraDefaults(Map.of("@accentColor", Stili.hex(Stili.KRYESORE)));
        FlatLightLaf.setup();
    }
}
