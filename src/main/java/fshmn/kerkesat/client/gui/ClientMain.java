package fshmn.kerkesat.client.gui;

import java.util.Map;

import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatLightLaf;

import fshmn.kerkesat.common.protokolli.Protokolli;

/** Pika e nisjes së klientit. Argumentet (opsionale): hosti dhe porti i serverit. */
//"Klasa ClientMain është pika kryesore e nisjes së aplikacionit klient.
//  Ajo e inicializon ndërfaqen grafike dhe hap dritaren e kyçjes, përmes së cilës përdoruesi lidhet me serverin."
public final class ClientMain {

    private ClientMain() {
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int porti = args.length > 1 ? Integer.parseInt(args[1]) : Protokolli.PORTI;
        //SwingUtilities.invokeLater() – Siguron që ndërfaqja grafike të krijohet dhe të ekzekutohet në Event Dispatch Thread (EDT),
        //  që është thread-i i Swing për ndërfaqen grafike.

        //Event Dispatch Thread (EDT) është thread-i (rrjedha e ekzekutimit) i veçantë në Java Swing 
        // që merret me ndërfaqen grafike të aplikacionit.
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
