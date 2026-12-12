package fshmn.kerkesat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fshmn.kerkesat.Mjedisi.Klienti;
import fshmn.kerkesat.client.rrjeti.GabimServeri;
import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.Njoftimi;
import fshmn.kerkesat.common.modeli.Statusi;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.common.protokolli.Ngarkesat.NdryshimStatusi;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.common.protokolli.Veprimi;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@DisplayName("Skenari konkurrues")
class KonkurrencaTest {

    @TempDir
    Path dosja;

    private Mjedisi mjedisi;
    private final List<Klienti> klientet = new ArrayList<>();

    @BeforeEach
    void nis() throws Exception {
        mjedisi = new Mjedisi(dosja);
    }

    @AfterEach
    void mbyll() throws Exception {
        klientet.forEach(Klienti::close);
        mjedisi.close();
    }

    @Test
    @DisplayName("Testi kryesor: 10 studentë paralelisht, pa humbje dhe pa vendime kontradiktore")
    void testiKryesor() throws Exception {
        List<Klienti> studentet = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            studentet.add(regjistro(mjedisi.student(i)));
        }
        List<Klienti> administrata =
                List.of(regjistro(mjedisi.admin(1)), regjistro(mjedisi.admin(2)), regjistro(mjedisi.admin(3)));
        List<Klienti> pergjegjesit = List.of(regjistro(mjedisi.pergjegjes(1)), regjistro(mjedisi.pergjegjes(2)));

        // 1. Dhjetë studentë paraqesin kërkesa në të njëjtin çast.
        List<Callable<KerkesaPermbledhje>> paraqitjet = new ArrayList<>();
        for (Klienti studenti : studentet) {
            paraqitjet.add(() -> studenti.kerko(Veprimi.PARAQIT_KERKESE, Mjedisi.vertetim()));
        }
        List<KerkesaPermbledhje> kerkesat = njekohesisht(paraqitjet);
        assertEquals(10, kerkesat.stream().map(KerkesaPermbledhje::id).distinct().count());
        assertEquals(10, mjedisi.numro("SELECT COUNT(*) FROM kerkesat"));
        assertEquals(10, mjedisi.numro("SELECT COUNT(*) FROM dokumentet"));

        // 2. Tre zyrtarë provojnë t'i marrin të gjitha: secila kërkesë i takon vetëm njërit.
        List<Callable<Boolean>> marrjet = new ArrayList<>();
        for (KerkesaPermbledhje k : kerkesat) {
            for (Klienti admini : administrata) {
                marrjet.add(() -> fiton(admini, Veprimi.MERR_NE_SHQYRTIM, k));
            }
        }
        assertEquals(10, fitoret(njekohesisht(marrjet)));

        // 3. Secili i përcjell të vetat te përgjegjësi.
        List<KerkesaPermbledhje> teMarrat = administrata.get(0).kerko(Veprimi.LISTO_KERKESAT, null);
        List<KerkesaPermbledhje> perVendim = new ArrayList<>();
        for (KerkesaPermbledhje k : teMarrat) {
            Klienti iZoti = administrata.stream()
                    .filter(a -> a.lidhja.perdoruesi().id() == k.administratoriId()).findFirst().orElseThrow();
            perVendim.add(iZoti.kerko(Veprimi.DERGO_TE_PERGJEGJESI,
                    new NdryshimStatusi(k.id(), k.versioni(), "E kontrolluar.")));
        }

        // 4. Njëri përgjegjës i aprovon të gjitha, tjetri i refuzon të gjitha, në të njëjtën kohë.
        List<Callable<Boolean>> vendimet = new ArrayList<>();
        for (KerkesaPermbledhje k : perVendim) {
            vendimet.add(() -> fiton(pergjegjesit.get(0), Veprimi.APROVO, k));
            vendimet.add(() -> fiton(pergjegjesit.get(1), Veprimi.REFUZO, k));
        }
        assertEquals(10, fitoret(njekohesisht(vendimet)));

        assertEquals(10, mjedisi.numro("SELECT COUNT(*) FROM vendimet"));
        assertEquals(0, mjedisi.numro("""
                SELECT COUNT(*) FROM kerkesat k JOIN vendimet v ON v.kerkesa_id = k.id
                WHERE v.vendimi <> k.statusi"""), "Statusi dhe vendimi duhet të përputhen");
        assertEquals(10, mjedisi.numro("""
                SELECT COUNT(*) FROM historiku WHERE statusi_ri IN ('APROVUAR', 'REFUZUAR')"""));
        assertEquals(0, mjedisi.numro("""
                SELECT COUNT(*) FROM kerkesat k
                WHERE k.versioni <> (SELECT COUNT(*) FROM historiku h WHERE h.kerkesa_id = k.id)"""),
                "Çdo version duhet të ketë saktësisht një zë në historik");

        // 5. Secili student merr saktësisht një vendim, dhe vetëm për kërkesën e vet.
        for (int i = 0; i < studentet.size(); i++) {
            int vendimeTeMarra = 0;
            while (vendimeTeMarra == 0) {
                Njoftimi n = studentet.get(i).prit(PushEvent.Lloji.NJOFTIM_I_RI);
                assertTrue(n != null, "Studenti " + (i + 1) + " nuk mori vendim");
                assertEquals(kerkesat.get(i).id(), n.kerkesaId());
                if (n.teksti().contains("APROVUA") || n.teksti().contains("REFUZUA")) {
                    vendimeTeMarra++;
                }
            }
        }
        assertEquals(10, mjedisi.numro("SELECT COUNT(*) FROM njoftimet n JOIN kerkesat k ON k.id = n.kerkesa_id "
                + "WHERE n.perdoruesi_id = k.studenti_id AND (teksti LIKE '%APROVUA.%' OR teksti LIKE '%REFUZUA.%')"));
    }

    @Test
    @DisplayName("Ngarkesë: 100 kërkesa nga 10 klientë, të gjitha të ruajtura dhe në kohë reale te administrata")
    void ngarkesa() throws Exception {
        Klienti admini = regjistro(mjedisi.admin(1));
        List<Callable<KerkesaPermbledhje>> paraqitjet = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            Klienti studenti = regjistro(mjedisi.student(i));
            for (int j = 0; j < 10; j++) {
                paraqitjet.add(() -> studenti.kerko(Veprimi.PARAQIT_KERKESE, Mjedisi.vertetim()));
            }
        }
        long fillimi = System.nanoTime();
        List<KerkesaPermbledhje> kerkesat = njekohesisht(paraqitjet);
        long ms = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - fillimi);
        System.out.println("NGARKESA: 100 kërkesa me dokument në " + ms + " ms");

        Set<Long> idte = new HashSet<>();
        kerkesat.forEach(k -> idte.add(k.id()));
        assertEquals(100, idte.size());
        assertEquals(100, mjedisi.numro("SELECT COUNT(*) FROM kerkesat"));

        Set<Long> teAdmini = new HashSet<>();
        while (teAdmini.size() < 100) {
            KerkesaPermbledhje k = admini.prit(PushEvent.Lloji.KERKESA_NDRYSHOI);
            assertTrue(k != null, "Administrata mori vetëm " + teAdmini.size() + " ngjarje");
            teAdmini.add(k.id());
        }
        assertEquals(idte, teAdmini);
    }

    @Test
    @DisplayName("Ngjarjet e një kërkese arrijnë me radhën në të cilën ndodhën")
    void radhaENgjarjeve() throws Exception {
        Klienti studenti = regjistro(mjedisi.student(1));
        Klienti admini = regjistro(mjedisi.admin(1));
        Klienti pergjegjesi = regjistro(mjedisi.pergjegjes(1));
        KerkesaPermbledhje k = studenti.kerko(Veprimi.PARAQIT_KERKESE, Mjedisi.vertetim());
        k = admini.kerko(Veprimi.MERR_NE_SHQYRTIM, new NdryshimStatusi(k.id(), k.versioni(), ""));
        k = admini.kerko(Veprimi.DERGO_TE_PERGJEGJESI, new NdryshimStatusi(k.id(), k.versioni(), "Ok."));
        pergjegjesi.kerko(Veprimi.APROVO, new NdryshimStatusi(k.id(), k.versioni(), "Ok."));

        List<Statusi> statuset = new ArrayList<>();
        while (statuset.size() < 4) {
            KerkesaPermbledhje ngjarja = studenti.prit(PushEvent.Lloji.KERKESA_NDRYSHOI);
            assertTrue(ngjarja != null, "Arritën vetëm " + statuset);
            statuset.add(ngjarja.statusi());
        }
        assertEquals(List.of(Statusi.PARAQITUR, Statusi.NE_SHQYRTIM, Statusi.TE_PERGJEGJESI, Statusi.APROVUAR),
                statuset);
    }

    // ------------------------------------------------------------------ ndihmëse

    private Klienti regjistro(Klienti klienti) {
        klientet.add(klienti);
        return klienti;
    }

    /** true nëse veprimi u krye, false nëse serveri e refuzoi me KONFLIKT; çdo gabim tjetër e rrëzon testin. */
    private static boolean fiton(Klienti klienti, Veprimi veprimi, KerkesaPermbledhje k) throws Exception {
        try {
            klienti.kerko(veprimi, new NdryshimStatusi(k.id(), k.versioni(), "Vendim nga testi."));
            return true;
        } catch (GabimServeri e) {
            assertEquals(KodiPergjigjes.KONFLIKT, e.kodi(), e.getMessage());
            return false;
        }
    }

    private static long fitoret(List<Boolean> rezultatet) {
        return rezultatet.stream().filter(r -> r).count();
    }

    /** I mban të gjitha thread-et te një CountDownLatch dhe i lëshon përnjëherë. */
    private static <T> List<T> njekohesisht(List<Callable<T>> punet) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(punet.size());
        CountDownLatch gati = new CountDownLatch(punet.size());
        CountDownLatch nisja = new CountDownLatch(1);
        try {
            List<Future<T>> teArdhmet = new ArrayList<>();
            for (Callable<T> puna : punet) {
                teArdhmet.add(pool.submit(() -> {
                    gati.countDown();
                    nisja.await();
                    return puna.call();
                }));
            }
            gati.await();
            nisja.countDown();
            List<T> rezultatet = new ArrayList<>();
            for (Future<T> eArdhme : teArdhmet) {
                rezultatet.add(eArdhme.get(60, TimeUnit.SECONDS));
            }
            return rezultatet;
        } finally {
            pool.shutdownNow();
        }
    }
}
