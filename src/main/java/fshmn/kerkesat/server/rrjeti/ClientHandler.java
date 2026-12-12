package fshmn.kerkesat.server.rrjeti;

import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.common.protokolli.MesazhIPavlefshemException;
import fshmn.kerkesat.common.protokolli.Protokolli;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.common.protokolli.Request;
import fshmn.kerkesat.common.protokolli.Response;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.Serializable;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Shërben një klient me dy thread-e:
 * <ul>
 *   <li><b>lexuesi</b> ({@link #run()}) lexon kërkesat dhe i përpunon një nga një;</li>
 *   <li><b>shkruesi</b> ({@link #shkruajMesazhet()}) i merr mesazhet nga radha dhe i shkruan në socket.</li>
 * </ul>
 *
 * <p>Në këtë socket duan të dërgojnë shumë thread-e: lexuesi dërgon përgjigje, ndërsa lexuesit e klientëve të
 * tjerë dërgojnë ngjarje. Po të shkruanin të gjithë drejtpërdrejt, bajtat e mesazheve do të përziheshin.
 * Prandaj të gjithë vendosin në {@link BlockingQueue} (prodhues) dhe vetëm shkruesi shkruan (konsumator).
 */
class ClientHandler implements Runnable {

    private static final int KAPACITETI_RADHES = 256;
    private static final int PRITJA_NE_RADHE_S = 30;

    private final Socket socket;
    private final Konfigurimi konfigurimi;
    private final KlientetELidhur klientet;
    private final RequestDispatcher dispatcher;
    private final ExecutorService shkruesit;
    private final BlockingQueue<Serializable> radha = new LinkedBlockingQueue<>(KAPACITETI_RADHES);

    /** volatile: e vendos lexuesi i këtij klienti, por e lexojnë edhe thread-et e klientëve të tjerë. */
    private volatile PerdoruesiInfo perdoruesi;

    ClientHandler(Socket socket, Konfigurimi konfigurimi, KlientetELidhur klientet, RequestDispatcher dispatcher,
                  ExecutorService shkruesit) {
        this.socket = socket;
        this.konfigurimi = konfigurimi;
        this.klientet = klientet;
        this.dispatcher = dispatcher;
        this.shkruesit = shkruesit;
    }

    PerdoruesiInfo perdoruesi() {
        return perdoruesi;
    }

    void kycur(PerdoruesiInfo info) {
        this.perdoruesi = info;
    }

    String adresa() {
        return socket.getRemoteSocketAddress().toString().replace("/", "");
    }

    /** Lexuesi. Çfarëdo që ndodh me këtë klient, gabimi nuk del jashtë kësaj metode: serveri vazhdon. */
    @Override
    public void run() {
        klientet.shto(this);
        Regjistri.info("U lidh " + adresa() + " (klientë aktivë: " + klientet.numri() + ")");
        Future<?> shkruesi = shkruesit.submit(this::shkruajMesazhet);
        String arsyeja = "u mbyll nga klienti";
        try {
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(konfigurimi.kohaPaAktivitetMs());
            DataInputStream hyrja = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            dergoPergjigje(new PushEvent(PushEvent.Lloji.MIRESEVINI, null));
            while (true) {
                dergoPergjigje(lexoDheTrajto(hyrja));
            }
        } catch (EOFException e) {
            // Klienti e mbylli lidhjen: përfundim i zakonshëm.
        } catch (SocketTimeoutException e) {
            arsyeja = "nuk u përgjigj për " + konfigurimi.kohaPaAktivitetMs() / 1000 + " s";
        } catch (IOException e) {
            arsyeja = "lidhja u këput (" + e.getMessage() + ")";
        } catch (InterruptedException e) {
            arsyeja = "serveri po mbyllet";
        } catch (RuntimeException e) {
            arsyeja = "gabim i papritur";
            Regjistri.gabim("Gabim te klienti " + adresa(), e);
        } finally {
            klientet.hiq(this);
            mbyll();
            shkruesi.cancel(true);   // interrupt: e zgjon shkruesin nëse po pret në radhë
            Regjistri.info("U shkëput " + emri() + ": " + arsyeja);
        }
    }

    private Response lexoDheTrajto(DataInputStream hyrja) throws IOException {
        try {
            int kufiri = perdoruesi == null ? Protokolli.MAX_PARA_KYCJES : Protokolli.MAX_KORNIZA;
            if (Protokolli.lexo(hyrja, kufiri) instanceof Request request && request.veprimi() != null) {
                return dispatcher.trajto(this, request);
            }
            return Response.gabim(0, KodiPergjigjes.E_PAVLEFSHME, "Pritej një Request me veprim.");
        } catch (MesazhIPavlefshemException e) {
            Regjistri.info("Mesazh i pavlefshëm nga " + emri() + ": " + e.getCause());
            return Response.gabim(0, KodiPergjigjes.E_PAVLEFSHME, "Mesazhi nuk mund të lexohet.");
        }
    }

    /** Shkruesi: i vetmi thread që shkruan në këtë socket. */
    private void shkruajMesazhet() {
        try {
            DataOutputStream dalja = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            while (true) {
                Protokolli.shkruaj(dalja, radha.take());
            }
        } catch (InterruptedException e) {
            // Lexuesi përfundoi; nuk ka më kujt t'i shkruhet.
        } catch (IOException e) {
            mbyll();   // e zgjon edhe lexuesin, i cili e përfundon pastrimin
        }
    }

    /** Thirret vetëm nga lexuesi. Nëse radha është plot, pret: klienti që s'lexon, s'merr as shërbim të ri. */
    private void dergoPergjigje(Serializable mesazhi) throws InterruptedException, IOException {
        if (!radha.offer(mesazhi, PRITJA_NE_RADHE_S, TimeUnit.SECONDS)) {
            throw new IOException("klienti nuk po i lexon përgjigjet");
        }
    }

    /**
     * Thirret nga thread-et e klientëve të tjerë, prandaj nuk guxon të presë për këtë klient. Nëse radha
     * është plot, klienti shkëputet; kur të rilidhet, e merr gjendjen e plotë nga databaza.
     */
    void dergoNgjarje(PushEvent ngjarja) {
        if (!radha.offer(ngjarja)) {
            mbyll();
        }
    }

    /** Mbyllja e socket-it i zgjon me përjashtim thread-et që janë të bllokuara në lexim ose shkrim. */
    void mbyll() {
        try {
            socket.close();
        } catch (IOException e) {
            Regjistri.gabim("Socket-i nuk u mbyll", e);
        }
    }

    private String emri() {
        PerdoruesiInfo p = perdoruesi;
        return p == null ? adresa() : p.username() + " (" + adresa() + ")";
    }
}
