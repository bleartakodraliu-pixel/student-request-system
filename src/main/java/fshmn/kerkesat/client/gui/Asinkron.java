package fshmn.kerkesat.client.gui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;

import fshmn.kerkesat.client.rrjeti.GabimServeri;

/** Ura ndërmjet thread-eve të rrjetit dhe Event Dispatch Thread, i vetmi që guxon të prekë komponentet Swing. */
final class Asinkron {

//Kjo klasë shërben si urë ndërmjet thread-eve që kryejnë operacione në sfond dhe
 //Event Dispatch Thread (EDT), i cili është thread-i përgjegjës për ndërfaqen grafike Swing.
 //Qëllimi kryesor është që operacionet e rrjetit të mos e bllokojnë ndërfaqen grafike dhe komponentët Swing të përditësohen vetëm nga EDT.

    private Asinkron() {
    }
//Kjo metodë pret përfundimin e një operacioni asinkron dhe pastaj thërret funksionin për sukses ose për gabim.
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
