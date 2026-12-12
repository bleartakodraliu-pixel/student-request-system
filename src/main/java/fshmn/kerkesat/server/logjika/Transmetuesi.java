package fshmn.kerkesat.server.logjika;

import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.protokolli.PushEvent;

import java.util.function.Predicate;

/** Dërgon ngjarje te klientët e lidhur. Logjika e biznesit nuk e di që prapa kësaj qëndrojnë sockets. */
public interface Transmetuesi {

    /** Nuk bllokohet dhe nuk hedh përjashtime: ngjarja vetëm vendoset në radhën e secilit klient. */
    void dergo(PushEvent ngjarja, Predicate<PerdoruesiInfo> marresit);
}
