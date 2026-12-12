package fshmn.kerkesat.client;

import fshmn.kerkesat.client.rrjeti.DegjuesiLidhjes;
import fshmn.kerkesat.client.rrjeti.GabimServeri;
import fshmn.kerkesat.client.rrjeti.LidhjaServerit;
import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;
import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.LlojiKerkeses;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.common.protokolli.Ngarkesat.KerkeseERe;
import fshmn.kerkesat.common.protokolli.Ngarkesat.NdryshimStatusi;
import fshmn.kerkesat.common.protokolli.Protokolli;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.common.protokolli.Veprimi;

import java.io.Serializable;
import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Demonstrimi i skenarit konkurrues ndaj një serveri që është duke punuar: 10 studentë paraqesin paralelisht,
 * 3 zyrtarë garojnë për të njëjtat kërkesa dhe 2 përgjegjës vendosin në të kundërt në të njëjtin çast.
 * Dritaret e hapura të klientëve i shohin ndryshimet në kohë reale.
 */
public final class SimulimiKonkurrues {

    private final String host;
    private final int porti;
    private final List<LidhjaServerit> lidhjet = new ArrayList<>();

    private SimulimiKonkurrues(String host, int porti) {
        this.host = host;
        this.porti = porti;
    }

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "localhost";
        int porti = args.length > 1 ? Integer.parseInt(args[1]) : Protokolli.PORTI;
        SimulimiKonkurrues simulimi = new SimulimiKonkurrues(host, porti);
        try {
            simulimi.nis();
        } catch (ConnectException e) {
            System.err.println("Serveri nuk u gjet në " + host + ":" + porti + ". Niseni së pari serverin.");
            System.exit(1);
        } finally {
            simulimi.lidhjet.forEach(LidhjaServerit::close);
        }
    }

    private void nis() throws Exception {
        List<LidhjaServerit> studentet = lidh("student", 10, "Student123!");
        List<LidhjaServerit> zyrtaret = lidh("admin", 3, "Admin123!");
        List<LidhjaServerit> pergjegjesit = lidh("pergjegjes", 2, "Pergjegjes123!");
        System.out.println("U lidhën " + lidhjet.size() + " klientë.\n");

        System.out.println("1. Dhjetë studentë paraqesin kërkesa në të njëjtin çast");
        List<Callable<KerkesaPermbledhje>> paraqitjet = new ArrayList<>();
        for (LidhjaServerit studenti : studentet) {
            paraqitjet.add(() -> (KerkesaPermbledhje) kerko(studenti, Veprimi.PARAQIT_KERKESE, formulari()));
        }
        List<KerkesaPermbledhje> kerkesat = njekohesisht(paraqitjet);
        System.out.println("   Të paraqitura: " + kerkesat.size() + ", numra të ndryshëm: "
                + kerkesat.stream().map(KerkesaPermbledhje::id).distinct().count() + "\n");

        System.out.println("2. Tre zyrtarë provojnë t'i marrin të gjitha kërkesat (30 tentime)");
        List<Callable<KerkesaPermbledhje>> marrjet = new ArrayList<>();
        for (KerkesaPermbledhje k : kerkesat) {
            for (LidhjaServerit zyrtari : zyrtaret) {
                marrjet.add(() -> provo(zyrtari, Veprimi.MERR_NE_SHQYRTIM, k, ""));
            }
        }
        List<KerkesaPermbledhje> teMarrat = teSuksesshmet(njekohesisht(marrjet));

        System.out.println("3. Secili zyrtar i përcjell kërkesat e veta te përgjegjësi");
        List<Callable<KerkesaPermbledhje>> percjelljet = new ArrayList<>();
        for (KerkesaPermbledhje k : teMarrat) {
            LidhjaServerit zyrtari = zyrtaret.stream()
                    .filter(z -> z.perdoruesi().id() == k.administratoriId()).findFirst().orElseThrow();
            percjelljet.add(() -> provo(zyrtari, Veprimi.DERGO_TE_PERGJEGJESI, k, "Dokumentacioni është i plotë."));
        }
        List<KerkesaPermbledhje> perVendim = teSuksesshmet(njekohesisht(percjelljet));

        System.out.println("4. Njëri përgjegjës aprovon, tjetri refuzon të njëjtat kërkesa (20 tentime)");
        List<Callable<KerkesaPermbledhje>> vendimet = new ArrayList<>();
        for (KerkesaPermbledhje k : perVendim) {
            vendimet.add(() -> provo(pergjegjesit.get(0), Veprimi.APROVO, k, "Kushtet plotësohen."));
            vendimet.add(() -> provo(pergjegjesit.get(1), Veprimi.REFUZO, k, "Kushtet nuk plotësohen."));
        }
        List<KerkesaPermbledhje> teVendosurat = teSuksesshmet(njekohesisht(vendimet));
        teVendosurat.forEach(k -> System.out.println("   Kërkesa #" + k.id() + ": " + k.statusi().etiketa()));

        boolean neRregull = teVendosurat.stream().map(KerkesaPermbledhje::id).distinct().count() == 10
                && teVendosurat.size() == 10;
        System.out.println(neRregull
                ? "\nREZULTATI: 10 kërkesa, 10 vendime, asnjë humbje dhe asnjë vendim kontradiktor."
                : "\nREZULTATI: GABIM – priteshin saktësisht 10 vendime, dolën " + teVendosurat.size());
    }

    private List<LidhjaServerit> lidh(String parashtesa, int numri, String fjalekalimi) throws Exception {
        List<LidhjaServerit> teReja = new ArrayList<>();
        for (int i = 1; i <= numri; i++) {
            LidhjaServerit lidhja = new LidhjaServerit(host, porti, parashtesa + i, fjalekalimi);
            lidhjet.add(lidhja);
            teReja.add(lidhja);
            lidhja.nis(new PaNgjarje());
        }
        return teReja;
    }

    private static KerkeseERe formulari() {
        byte[] dokumenti = "%PDF-1.4 dokument nga simulimi".getBytes(StandardCharsets.UTF_8);
        return new KerkeseERe(UUID.randomUUID(), LlojiKerkeses.VERTETIM_STUDENTI,
                Map.of("qellimi", "Bursë", "gjuha", "Shqip", "kopje", "1"),
                "Kërkesë nga simulimi konkurrues.", List.of(new DokumentMePermbajtje("simulimi.pdf", dokumenti)));
    }

    private static Serializable kerko(LidhjaServerit lidhja, Veprimi veprimi, Serializable teDhenat) throws Exception {
        return lidhja.dergo(veprimi, teDhenat).get(60, TimeUnit.SECONDS);
    }

    /** Kthen null kur serveri e refuzon me KONFLIKT, pra kur dikush tjetër ishte më i shpejtë. */
    private static KerkesaPermbledhje provo(LidhjaServerit lidhja, Veprimi veprimi, KerkesaPermbledhje k,
                                            String teksti) throws Exception {
        try {
            return (KerkesaPermbledhje) kerko(lidhja, veprimi, new NdryshimStatusi(k.id(), k.versioni(), teksti));
        } catch (ExecutionException e) {
            if (e.getCause() instanceof GabimServeri gabimi && gabimi.kodi() == KodiPergjigjes.KONFLIKT) {
                return null;
            }
            throw e;
        }
    }

    private static List<KerkesaPermbledhje> teSuksesshmet(List<KerkesaPermbledhje> rezultatet) {
        List<KerkesaPermbledhje> tePranuara = rezultatet.stream().filter(k -> k != null).toList();
        System.out.println("   Të pranuara: " + tePranuara.size() + ", të refuzuara me KONFLIKT: "
                + (rezultatet.size() - tePranuara.size()) + "\n");
        return tePranuara;
    }

    /** Të gjitha thread-et presin te {@code nisja} dhe lëshohen përnjëherë. */
    private static <T> List<T> njekohesisht(List<Callable<T>> punet) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(punet.size());
        CountDownLatch nisja = new CountDownLatch(1);
        try {
            List<Future<T>> teArdhmet = new ArrayList<>();
            for (Callable<T> puna : punet) {
                teArdhmet.add(pool.submit(() -> {
                    nisja.await();
                    return puna.call();
                }));
            }
            nisja.countDown();
            List<T> rezultatet = new ArrayList<>();
            for (Future<T> eArdhme : teArdhmet) {
                rezultatet.add(eArdhme.get());
            }
            return rezultatet;
        } finally {
            pool.shutdownNow();
        }
    }

    /** Simulimi i lexon rezultatet nga përgjigjet; ngjarjet në kohë reale i duhen vetëm GUI-së. */
    private static class PaNgjarje implements DegjuesiLidhjes {
        @Override
        public void ngjarje(PushEvent ngjarja) {
        }

        @Override
        public void uShkeput() {
        }

        @Override
        public void uRilidh() {
        }
    }
}
