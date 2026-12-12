package fshmn.kerkesat.client.gui;

import fshmn.kerkesat.client.rrjeti.GabimServeri;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;

/** Ura ndërmjet thread-eve të rrjetit dhe Event Dispatch Thread, i vetmi që guxon të prekë komponentet Swing. */
final class Asinkron {

    private Asinkron() {
    }

    static <T> void prit(CompletableFuture<T> puna, Consumer<T> neSukses, Consumer<String> neGabim) {
        puna.whenComplete((rezultati, gabimi) -> SwingUtilities.invokeLater(() -> {
            if (gabimi == null) {
                neSukses.accept(rezultati);
            } else {
                neGabim.accept(mesazhi(gabimi));
            }
        }));
    }

    static String mesazhi(Throwable gabimi) {
        Throwable shkaku = gabimi;
        while (shkaku instanceof CompletionException && shkaku.getCause() != null) {
            shkaku = shkaku.getCause();
        }
        if (shkaku instanceof GabimServeri || shkaku instanceof IOException
                || shkaku instanceof UncheckedIOException) {
            return shkaku.getMessage();
        }
        if (shkaku instanceof TimeoutException) {
            return "Serveri nuk u përgjigj me kohë. Provoni përsëri.";
        }
        return "Gabim i papritur: " + shkaku;
    }
}
