package fshmn.kerkesat.server.logjika;

import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Kyçe (locks) sipas kërkesës: dy veprime mbi të njëjtën kërkesë presin njëri-tjetrin,
 * ndërsa veprimet mbi kërkesa të ndryshme ecin paralelisht.
 *
 * <p>Numri i kyçeve është fiks (kërkesa me id 5 përdor kyçin 5 % 64), prandaj memoria nuk rritet me
 * numrin e kërkesave. Një thread mban më së shumti një kyç në të njëjtën kohë, prandaj nuk ka deadlock.
 */
public class KycatEKerkesave {

    private static final int NUMRI = 64;

    private final Lock[] kycat = new Lock[NUMRI];

    public KycatEKerkesave() {
        for (int i = 0; i < NUMRI; i++) {
            kycat[i] = new ReentrantLock(true);   // fair: kush pret më gjatë, hyn i pari
        }
    }

    public <T> T meKyc(long kerkesaId, Supplier<T> veprimi) {
        Lock kyci = kycat[(int) Math.floorMod(kerkesaId, (long) NUMRI)];
        kyci.lock();
        try {
            return veprimi.get();
        } finally {
            kyci.unlock();
        }
    }
}
