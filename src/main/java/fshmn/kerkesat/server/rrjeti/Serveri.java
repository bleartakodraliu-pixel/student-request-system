package fshmn.kerkesat.server.rrjeti;

import fshmn.kerkesat.common.protokolli.Protokolli;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.server.db.AuditimiDao;
import fshmn.kerkesat.server.db.Databaza;
import fshmn.kerkesat.server.db.KerkesaDao;
import fshmn.kerkesat.server.db.NjoftimiDao;
import fshmn.kerkesat.server.db.PerdoruesiDao;
import fshmn.kerkesat.server.logjika.AuthService;
import fshmn.kerkesat.server.logjika.DepoDokumenteve;
import fshmn.kerkesat.server.logjika.KerkesaService;
import fshmn.kerkesat.server.logjika.TeDhenatDemo;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pranon lidhjet TCP dhe ia jep secilën një thread-i nga pool-i.
 *
 * <p>Semafori ka aq leje sa ka vende në pool. Pa të, klienti i tepërt do të priste pa afat në radhën e
 * pool-it pa e ditur pse; me të, merr menjëherë përgjigjen "serveri është i zënë".
 */
public class Serveri implements AutoCloseable {

    private final Konfigurimi konfigurimi;
    private final Databaza databaza;
    private final DepoDokumenteve depo;
    private final KlientetELidhur klientet = new KlientetELidhur();
    private final RequestDispatcher dispatcher;

    private final Semaphore vendetELira;
    private final ExecutorService lexuesit;
    private final ExecutorService shkruesit;

    private ServerSocket serverSocket;

    public Serveri(Konfigurimi konfigurimi) {
        this.konfigurimi = konfigurimi;
        this.databaza = new Databaza(konfigurimi.dosja().resolve("kerkesat.db"));
        this.depo = new DepoDokumenteve(konfigurimi.dosja().resolve("dokumentet"));

        PerdoruesiDao perdoruesit = new PerdoruesiDao();
        new TeDhenatDemo(databaza, perdoruesit).shtoNeseEshteBosh();
        KerkesaService kerkesat = new KerkesaService(
                databaza, new KerkesaDao(), new NjoftimiDao(), perdoruesit, depo, klientet);
        this.dispatcher = new RequestDispatcher(
                new AuthService(databaza, perdoruesit), kerkesat, databaza, new AuditimiDao());

        this.vendetELira = new Semaphore(konfigurimi.maxKliente());
        this.lexuesit = Executors.newFixedThreadPool(konfigurimi.maxKliente(), meEmer("lexuesi"));
        this.shkruesit = Executors.newCachedThreadPool(meEmer("shkruesi"));
    }

    private static ThreadFactory meEmer(String emri) {
        AtomicInteger numeruesi = new AtomicInteger();
        return puna -> new Thread(puna, emri + "-" + numeruesi.incrementAndGet());
    }

    public void nis() throws IOException {
        serverSocket = new ServerSocket();
        serverSocket.setReuseAddress(true);   // lejon rinisjen e menjëhershme në të njëjtin port
        serverSocket.bind(new InetSocketAddress(konfigurimi.porti()));
        new Thread(this::pranoKlientet, "pranuesi").start();
        Regjistri.info("Serveri po dëgjon në portin " + porti());
    }

    public int porti() {
        return serverSocket.getLocalPort();
    }

    private void pranoKlientet() {
        while (!serverSocket.isClosed()) {
            try {
                Socket socket = serverSocket.accept();
                if (vendetELira.tryAcquire()) {
                    jepjaNjeThreadi(socket);
                } else {
                    refuzo(socket);
                }
            } catch (IOException e) {
                if (!serverSocket.isClosed()) {
                    Regjistri.gabim("Pranimi i një klienti dështoi", e);
                }
            }
        }
    }

    private void jepjaNjeThreadi(Socket socket) throws IOException {
        try {
            lexuesit.execute(() -> sherbe(socket));
        } catch (RejectedExecutionException e) {   // serveri nisi të mbyllet pikërisht tani
            vendetELira.release();
            socket.close();
        }
    }

    private void sherbe(Socket socket) {
        try {
            new ClientHandler(socket, konfigurimi, klientet, dispatcher, shkruesit).run();
        } finally {
            vendetELira.release();
        }
    }

    private void refuzo(Socket socket) throws IOException {
        Regjistri.info("U refuzua " + socket.getRemoteSocketAddress() + ": janë lidhur "
                + konfigurimi.maxKliente() + " klientë");
        try (socket) {
            Protokolli.shkruaj(new DataOutputStream(socket.getOutputStream()),
                    new PushEvent(PushEvent.Lloji.SERVERI_I_ZENE, null));
        }
    }

    /** Ndalon pranimin, i shkëput klientët, pret punët në vazhdim dhe në fund e mbyll databazën. */
    @Override
    public void close() throws IOException {
        serverSocket.close();
        lexuesit.shutdown();
        klientet.mbyllTeGjithe();
        try {
            if (!lexuesit.awaitTermination(10, TimeUnit.SECONDS)) {
                lexuesit.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        shkruesit.shutdownNow();
        depo.close();
        databaza.close();
        Regjistri.info("Serveri u mbyll");
    }
}
