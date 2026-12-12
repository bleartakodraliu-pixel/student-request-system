package fshmn.kerkesat.server.rrjeti;

import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.server.logjika.Transmetuesi;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Të gjitha lidhjet aktive. Shumë thread-e shtojnë, heqin dhe kalojnë nëpër to njëkohësisht,
 * prandaj përdoret një bashkësi e bazuar në {@link ConcurrentHashMap}.
 */
class KlientetELidhur implements Transmetuesi {

    private final Set<ClientHandler> klientet = ConcurrentHashMap.newKeySet();
    private volatile boolean poMbyllet;

    void shto(ClientHandler klienti) {
        klientet.add(klienti);
        if (poMbyllet) {   // u lidh pasi mbyllTeGjithe() kishte kaluar nëpër listë
            klienti.mbyll();
        }
    }

    void hiq(ClientHandler klienti) {
        klientet.remove(klienti);
    }

    int numri() {
        return klientet.size();
    }

    @Override
    public void dergo(PushEvent ngjarja, Predicate<PerdoruesiInfo> marresit) {
        for (ClientHandler klienti : klientet) {
            PerdoruesiInfo perdoruesi = klienti.perdoruesi();
            if (perdoruesi != null && marresit.test(perdoruesi)) {
                klienti.dergoNgjarje(ngjarja);
            }
        }
    }

    void mbyllTeGjithe() {
        poMbyllet = true;
        klientet.forEach(ClientHandler::mbyll);
    }
}
