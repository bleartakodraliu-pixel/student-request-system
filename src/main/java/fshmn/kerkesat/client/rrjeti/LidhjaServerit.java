package fshmn.kerkesat.client.rrjeti;

import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.common.protokolli.MesazhIPavlefshemException;
import fshmn.kerkesat.common.protokolli.Ngarkesat.Kredencialet;
import fshmn.kerkesat.common.protokolli.Protokolli;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.common.protokolli.Request;
import fshmn.kerkesat.common.protokolli.Response;
import fshmn.kerkesat.common.protokolli.Veprimi;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentNavigableMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lidhja e klientit me serverin.
 *
 * <p>{@link #dergo} nuk bllokohet: kthen një {@link CompletableFuture} që plotësohet kur të arrijë përgjigjja me
 * të njëjtin numër. Një thread dërgon (bashkë me PING-un periodik) dhe një thread dëgjon përgjigjet e ngjarjet.
 * Kur lidhja këputet, thread-i dëgjues provon të rilidhet derisa t'ia dalë ose derisa klienti të mbyllet.
 */
public class LidhjaServerit implements AutoCloseable {

    private static final int KOHA_E_LIDHJES_MS = 5_000;
    private static final int PRITJA_PARA_RILIDHJES_MS = 2_000;
    private static final int KOHA_E_PERGJIGJES_S = 90;

    private final InetSocketAddress adresa;
    private final Kredencialet kredencialet;   // vetëm në memorie, për rilidhje automatike
    private final AtomicLong numeruesi = new AtomicLong();
    /** Kërkesat pa përgjigje, të renditura sipas numrit, pra sipas radhës së dërgimit. */
    private final ConcurrentNavigableMap<Long, CompletableFuture<Serializable>> nePritje =
            new ConcurrentSkipListMap<>();
    private final ScheduledExecutorService derguesi =
            Executors.newSingleThreadScheduledExecutor(puna -> threadDaemon(puna, "derguesi"));

    private volatile Socket socket;
    private volatile DataOutputStream dalja;
    private volatile DataInputStream hyrja;
    private volatile boolean mbyllur;
    private volatile DegjuesiLidhjes degjuesi;

    private final PerdoruesiInfo perdoruesi;

    /** Lidhet dhe kyçet. Bllokohet, prandaj nuk guxon të thirret nga thread-i i GUI-së. */
    public LidhjaServerit(String host, int porti, String username, String fjalekalimi)
            throws IOException, GabimServeri {
        this.adresa = new InetSocketAddress(host, porti);
        this.kredencialet = new Kredencialet(username, fjalekalimi);
        this.perdoruesi = lidhuDheKycu();
    }

    private static Thread threadDaemon(Runnable puna, String emri) {
        Thread thread = new Thread(puna, emri);
        thread.setDaemon(true);
        return thread;
    }

    public PerdoruesiInfo perdoruesi() {
        return perdoruesi;
    }

    /** E nis dëgjimin. Thirret një herë, pasi dëgjuesi të jetë gati t'i pranojë ngjarjet. */
    public void nis(DegjuesiLidhjes degjuesi) {
        this.degjuesi = degjuesi;
        threadDaemon(this::degjo, "degjuesi").start();
        derguesi.scheduleAtFixedRate(() -> dergo(Veprimi.PING, null),
                Protokolli.INTERVALI_PING_MS, Protokolli.INTERVALI_PING_MS, TimeUnit.MILLISECONDS);
    }

    // ------------------------------------------------------------------ dërgimi

    /**
     * Përfundon me të dhënat e përgjigjes, me {@link GabimServeri} nëse serveri e refuzon veprimin,
     * ose me {@link IOException} nëse këputet lidhja para se të arrijë përgjigjja.
     *
     * <p>synchronized: numri dhe vendi në radhën e dërgimit caktohen bashkë, prandaj kanë të njëjtën renditje.
     */
    public synchronized CompletableFuture<Serializable> dergo(Veprimi veprimi, Serializable teDhenat) {
        Request request = new Request(numeruesi.incrementAndGet(), veprimi, teDhenat);
        CompletableFuture<Serializable> pergjigjja = new CompletableFuture<>();
        if (mbyllur) {
            pergjigjja.completeExceptionally(new IOException("Lidhja është mbyllur"));
            return pergjigjja;
        }
        nePritje.put(request.nr(), pergjigjja);
        pergjigjja.orTimeout(KOHA_E_PERGJIGJES_S, TimeUnit.SECONDS)
                .whenComplete((rezultati, gabimi) -> nePritje.remove(request.nr()));
        // Një thread i vetëm dërgon, prandaj kornizat nuk përzihen dhe ngarkimi i dokumenteve nuk e ngrin GUI-në.
        derguesi.execute(() -> {
            try {
                Protokolli.shkruaj(dalja, request);
            } catch (IOException e) {
                pergjigjja.completeExceptionally(new IOException("Nuk ka lidhje me serverin", e));
            }
        });
        return pergjigjja;
    }

    // ------------------------------------------------------------------ dëgjimi dhe rilidhja

    private void degjo() {
        while (!mbyllur) {
            try {
                while (true) {
                    trajto(Protokolli.lexo(hyrja, Protokolli.MAX_KORNIZA));
                }
            } catch (IOException | MesazhIPavlefshemException e) {
                mbyllSocketin();
            }
            deshtoNePritje();
            if (!mbyllur) {
                degjuesi.uShkeput();
                if (rilidhu()) {
                    degjuesi.uRilidh();
                }
            }
        }
    }

    private void trajto(Object mesazhi) {
        if (mesazhi instanceof PushEvent ngjarja) {
            degjuesi.ngjarje(ngjarja);
        } else if (mesazhi instanceof Response response) {
            CompletableFuture<Serializable> pergjigjja = gjejNePritje(response.nr());
            if (pergjigjja == null) {
                return;   // përgjigje që erdhi pas skadimit të afatit
            }
            if (response.kodi() == KodiPergjigjes.OK) {
                pergjigjja.complete(response.teDhenat());
            } else {
                pergjigjja.completeExceptionally(new GabimServeri(response.kodi(), response.mesazhi()));
            }
        }
    }

    /**
     * Kur serveri nuk e kupton mesazhin, as numrin e tij nuk e di dhe përgjigjet me nr 0. Meqë përgjigjet vijnë
     * me radhën e kërkesave, ajo i takon kërkesës më të vjetër në pritje.
     */
    private CompletableFuture<Serializable> gjejNePritje(long nr) {
        if (nr != 0) {
            return nePritje.get(nr);
        }
        var meEVjetra = nePritje.firstEntry();
        return meEVjetra == null ? null : meEVjetra.getValue();
    }

    private void deshtoNePritje() {
        for (CompletableFuture<Serializable> pergjigjja : nePritje.values()) {
            pergjigjja.completeExceptionally(
                    new IOException("Lidhja me serverin u këput para se të vinte përgjigjja"));
        }
    }

    private boolean rilidhu() {
        while (!mbyllur) {
            try {
                Thread.sleep(PRITJA_PARA_RILIDHJES_MS);
                lidhuDheKycu();
                return true;
            } catch (IOException | GabimServeri e) {
                // Serveri ende nuk është gati; provohet përsëri.
            } catch (InterruptedException e) {
                return false;
            }
        }
        return false;
    }

    /** Hapja e lidhjes: prit MIRESEVINI, dërgo HYR, prit përgjigjen. */
    private PerdoruesiInfo lidhuDheKycu() throws IOException, GabimServeri {
        Socket iRi = new Socket();
        try {
            iRi.connect(adresa, KOHA_E_LIDHJES_MS);
            iRi.setTcpNoDelay(true);
            iRi.setSoTimeout(Protokolli.KOHA_PA_AKTIVITET_MS);
            DataInputStream hyrjaERe = new DataInputStream(new BufferedInputStream(iRi.getInputStream()));
            DataOutputStream daljaERe = new DataOutputStream(new BufferedOutputStream(iRi.getOutputStream()));

            if (!(Protokolli.lexo(hyrjaERe, Protokolli.MAX_KORNIZA) instanceof PushEvent pershendetja)) {
                throw new IOException("Kjo adresë nuk është serveri i kërkesave");
            }
            if (pershendetja.lloji() == PushEvent.Lloji.SERVERI_I_ZENE) {
                throw new IOException("Serveri është i zënë; provoni pak më vonë");
            }
            Protokolli.shkruaj(daljaERe, new Request(0, Veprimi.HYR, kredencialet));
            Response response = lexoPergjigjen(hyrjaERe);
            if (response.kodi() != KodiPergjigjes.OK) {
                throw new GabimServeri(response.kodi(), response.mesazhi());
            }

            this.socket = iRi;
            this.hyrja = hyrjaERe;
            this.dalja = daljaERe;
            if (mbyllur) {   // klienti u mbyll ndërsa po rilidheshim
                iRi.close();
            }
            return (PerdoruesiInfo) response.teDhenat();
        } catch (MesazhIPavlefshemException e) {
            iRi.close();
            throw new IOException("Përgjigje e pakuptueshme nga serveri", e);
        } catch (IOException | GabimServeri e) {
            iRi.close();
            throw e;
        }
    }

    /**
     * Një ngjarje mund të arrijë para përgjigjes së HYR. Këtu ajo anashkalohet pa humbje, sepse menjëherë pas
     * kyçjes klienti e kërkon listën e plotë.
     */
    private static Response lexoPergjigjen(DataInputStream hyrja) throws IOException, MesazhIPavlefshemException {
        while (true) {
            if (Protokolli.lexo(hyrja, Protokolli.MAX_KORNIZA) instanceof Response response) {
                return response;
            }
        }
    }

    private void mbyllSocketin() {
        try {
            socket.close();
        } catch (IOException e) {
            // Lidhja po braktiset gjithsesi.
        }
    }

    @Override
    public void close() {
        mbyllur = true;
        mbyllSocketin();      // e zgjon thread-in dëgjues nga leximi
        derguesi.shutdownNow();
        deshtoNePritje();
    }
}
