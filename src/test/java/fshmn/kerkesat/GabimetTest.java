package fshmn.kerkesat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fshmn.kerkesat.Mjedisi.Klienti;
import fshmn.kerkesat.client.rrjeti.GabimServeri;
import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;
import fshmn.kerkesat.common.modeli.KerkesaDetaje;
import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.LlojiKerkeses;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.common.protokolli.Ngarkesat.KerkeseERe;
import fshmn.kerkesat.common.protokolli.Ngarkesat.Kredencialet;
import fshmn.kerkesat.common.protokolli.Ngarkesat.MesazhIRi;
import fshmn.kerkesat.common.protokolli.Ngarkesat.NdryshimStatusi;
import fshmn.kerkesat.common.protokolli.Protokolli;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.common.protokolli.Request;
import fshmn.kerkesat.common.protokolli.Response;
import fshmn.kerkesat.common.protokolli.Veprimi;
import fshmn.kerkesat.server.rrjeti.Konfigurimi;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@DisplayName("Skenari i gabimit")
class GabimetTest {

    @TempDir
    Path dosja;

    @Test
    @DisplayName("Shkëputja në mes të mesazhit nuk e prek serverin as klientët e tjerë")
    void shkeputjeEPapritur() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(dosja); Klienti tjetri = mjedisi.student(2)) {
            try (SocketIPaperpunuar i = new SocketIPaperpunuar(mjedisi)) {
                i.hyr("student1", "Student123!");
                i.dalja.writeInt(5000);            // premton 5000 bajta…
                i.dalja.write(new byte[100]);      // …i dërgon 100 dhe zhduket
                i.dalja.flush();
                i.socket.setSoLinger(true, 0);     // RST në vend të mbylljes së rregullt
            }
            assertTrue(mundTePunoje(tjetri));
            assertEquals(1, mjedisi.numro("SELECT COUNT(*) FROM kerkesat"), "Kërkesa e papërfunduar nuk ruhet");
        }
    }

    @Test
    @DisplayName("Një program i huaj (p.sh. shfletues) shkëputet, serveri vazhdon")
    void protokollIHuaj() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(dosja)) {
            try (SocketIPaperpunuar i = new SocketIPaperpunuar(mjedisi)) {
                i.dalja.write("GET / HTTP/1.1\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                i.dalja.flush();
                assertEquals(-1, i.lexoDeriNeFund(), "Serveri duhet ta mbyllë lidhjen");
            }
            try (Klienti klienti = mjedisi.student(1)) {
                assertTrue(mundTePunoje(klienti));
            }
        }
    }

    @Test
    @DisplayName("Mesazhi i pavlefshëm refuzohet dhe e njëjta lidhje vazhdon të punojë")
    void mesazhIPavlefshem() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(dosja); SocketIPaperpunuar i = new SocketIPaperpunuar(mjedisi)) {
            i.hyr("student1", "Student123!");

            i.dalja.writeInt(3);
            i.dalja.write(new byte[] {1, 2, 3});
            assertEquals(KodiPergjigjes.E_PAVLEFSHME, i.lexoPergjigje().kodi());

            // Klasë jashtë listës së lejuar: filtri e ndal para se të krijohet objekti.
            Protokolli.shkruaj(i.dalja, new Request(7, Veprimi.PING, new PriorityQueue<>(List.of(1, 2))));
            assertEquals(KodiPergjigjes.E_PAVLEFSHME, i.lexoPergjigje().kodi());

            // Tip i gabuar i të dhënave për këtë veprim.
            Protokolli.shkruaj(i.dalja, new Request(8, Veprimi.APROVO, "tekst"));
            assertEquals(KodiPergjigjes.E_PAAUTORIZUAR, i.lexoPergjigje().kodi());
            Protokolli.shkruaj(i.dalja, new Request(9, Veprimi.PARAQIT_KERKESE, "tekst"));
            assertEquals(KodiPergjigjes.E_PAVLEFSHME, i.lexoPergjigje().kodi());

            Protokolli.shkruaj(i.dalja, new Request(10, Veprimi.PING, null));
            assertEquals(KodiPergjigjes.OK, i.lexoPergjigje().kodi());
        }
    }

    @Test
    @DisplayName("Klienti nuk pret pa fund kur serveri nuk arrin ta lexojë mesazhin e tij")
    void mesazhIPalexueshemIKthehetKlientit() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(dosja); Klienti klienti = mjedisi.student(1)) {
            refuzohet(KodiPergjigjes.E_PAVLEFSHME,
                    () -> klienti.kerko(Veprimi.MERR_DETAJET, new PriorityQueue<>(List.of(1, 2))));
            assertTrue(mundTePunoje(klienti));
        }
    }

    @Test
    @DisplayName("Formularët e pavlefshëm refuzohen dhe nuk lënë gjurmë në databazë")
    void formulareTePavlefshem() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(dosja); Klienti s = mjedisi.student(1)) {
            Map<String, String> sakte = Map.of("lenda", "Programimi i distribuar", "data_provimit", "2026-06-15");
            List<DokumentMePermbajtje> raporti = List.of(Mjedisi.pdf("raporti.pdf"));
            List<DokumentMePermbajtje> iRreme = List.of(
                    new DokumentMePermbajtje("raporti.pdf", "MZ program".getBytes(StandardCharsets.US_ASCII)));
            List<DokumentMePermbajtje> meShteg = List.of(Mjedisi.pdf("../../etc/raporti.pdf"));
            List<DokumentMePermbajtje> iMadh = List.of(
                    new DokumentMePermbajtje("raporti.pdf", new byte[Protokolli.MAX_DOKUMENTI + 1]));

            refuzohet(s, shtyrje(Map.of("lenda", "Programimi"), "Arsyeja", raporti));
            refuzohet(s, shtyrje(Map.of("lenda", "Programimi", "data_provimit", "nesër"), "Arsyeja", raporti));
            refuzohet(s, shtyrje(sakte, "   ", raporti));
            refuzohet(s, shtyrje(sakte, "Arsyeja", List.of()));
            refuzohet(s, shtyrje(sakte, "Arsyeja", iRreme));
            refuzohet(s, shtyrje(sakte, "Arsyeja", meShteg));
            refuzohet(s, shtyrje(sakte, "Arsyeja", iMadh));

            assertEquals(0, mjedisi.numro("SELECT COUNT(*) FROM kerkesat"));
            assertEquals(0, dosja.resolve("dokumentet").toFile().list().length);
            s.kerko(Veprimi.PARAQIT_KERKESE, shtyrje(sakte, "Arsyeja", raporti));
        }
    }

    @Test
    @DisplayName("Veprimet e paautorizuara refuzohen dhe shënohen në auditim")
    void veprimeTePaautorizuara() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(dosja);
             Klienti studenti = mjedisi.student(1);
             Klienti studentTjeter = mjedisi.student(2);
             Klienti admini = mjedisi.admin(1);
             Klienti adminTjeter = mjedisi.admin(2);
             Klienti pergjegjesi = mjedisi.pergjegjes(1)) {

            KerkesaPermbledhje k = studenti.kerko(Veprimi.PARAQIT_KERKESE, Mjedisi.vertetim());
            KerkesaDetaje detajet = studenti.kerko(Veprimi.MERR_DETAJET, k.id());
            NdryshimStatusi ndryshimi = new NdryshimStatusi(k.id(), k.versioni(), "Provë");

            // Roli i gabuar
            refuzohet(KodiPergjigjes.E_PAAUTORIZUAR, () -> studenti.kerko(Veprimi.APROVO, ndryshimi));
            refuzohet(KodiPergjigjes.E_PAAUTORIZUAR, () -> admini.kerko(Veprimi.APROVO, ndryshimi));
            refuzohet(KodiPergjigjes.E_PAAUTORIZUAR, () -> pergjegjesi.kerko(Veprimi.MERR_NE_SHQYRTIM, ndryshimi));

            // Kërkesa e tjetërkujt
            refuzohet(KodiPergjigjes.E_PAAUTORIZUAR, () -> studentTjeter.kerko(Veprimi.MERR_DETAJET, k.id()));
            refuzohet(KodiPergjigjes.E_PAAUTORIZUAR, () -> studentTjeter.kerko(Veprimi.SHKARKO_DOKUMENT,
                    detajet.dokumentet().get(0).id()));
            refuzohet(KodiPergjigjes.E_PAAUTORIZUAR, () -> studentTjeter.kerko(Veprimi.DERGO_MESAZH,
                    new MesazhIRi(k.id(), "Përshëndetje")));
            List<KerkesaPermbledhje> listaETjetrit = studentTjeter.kerko(Veprimi.LISTO_KERKESAT, null);
            assertTrue(listaETjetrit.isEmpty());

            // Përgjegjësi nuk e sheh dhe nuk vendos para se t'ia përcjellë administrata
            refuzohet(KodiPergjigjes.E_PAAUTORIZUAR, () -> pergjegjesi.kerko(Veprimi.APROVO, ndryshimi));

            // Kërkesën e përcjell vetëm zyrtari që e ka marrë
            KerkesaPermbledhje eMarre = admini.kerko(Veprimi.MERR_NE_SHQYRTIM, ndryshimi);
            refuzohet(KodiPergjigjes.E_PAAUTORIZUAR, () -> adminTjeter.kerko(Veprimi.DERGO_TE_PERGJEGJESI,
                    new NdryshimStatusi(k.id(), eMarre.versioni(), "Provë")));

            // Vendimi pa arsyetim
            KerkesaPermbledhje tePergjegjesi = admini.kerko(Veprimi.DERGO_TE_PERGJEGJESI,
                    new NdryshimStatusi(k.id(), eMarre.versioni(), "Në rregull"));
            refuzohet(KodiPergjigjes.E_PAVLEFSHME, () -> pergjegjesi.kerko(Veprimi.REFUZO,
                    new NdryshimStatusi(k.id(), tePergjegjesi.versioni(), " ")));

            assertEquals(8, mjedisi.numro("SELECT COUNT(*) FROM auditimi WHERE rezultati = 'E_PAAUTORIZUAR'"));
        }
    }

    @Test
    @DisplayName("Pa u kyçur nuk lejohet asgjë; pas 5 fjalëkalimeve të gabuara llogaria bllokohet")
    void autentikimi() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(dosja)) {
            try (SocketIPaperpunuar i = new SocketIPaperpunuar(mjedisi)) {
                Protokolli.shkruaj(i.dalja, new Request(1, Veprimi.LISTO_KERKESAT, null));
                assertEquals(KodiPergjigjes.JO_I_KYCUR, i.lexoPergjigje().kodi());
            }
            for (int i = 0; i < 5; i++) {
                refuzohet(KodiPergjigjes.JO_I_KYCUR, () -> mjedisi.new Klienti("student1", "gabim"));
            }
            refuzohet(KodiPergjigjes.JO_I_KYCUR, () -> mjedisi.student(1));   // i saktë, por i bllokuar
            mjedisi.student(2).close();                                       // të tjerët nuk preken
            assertEquals(0, mjedisi.numro("SELECT COUNT(*) FROM perdoruesit WHERE fjalekalimi_hash LIKE '%123!%'"));
        }
    }

    @Test
    @DisplayName("Kur serveri mbushet, klienti i tepërt refuzohet; kur lirohet një vend, pranohet")
    void serveriIZene() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(new Konfigurimi(0, dosja, 2, Protokolli.KOHA_PA_AKTIVITET_MS));
             Klienti iPari = mjedisi.student(1)) {
            Klienti iDyti = mjedisi.student(2);
            IOException gabimi = assertThrows(IOException.class, () -> mjedisi.student(3));
            assertTrue(gabimi.getMessage().contains("i zënë"), gabimi.getMessage());
            iDyti.close();

            Klienti iTreti = null;
            for (int prova = 0; iTreti == null && prova < 50; prova++) {
                try {
                    iTreti = mjedisi.student(3);
                } catch (IOException e) {
                    Thread.sleep(50);   // serveri ende nuk e ka vërejtur largimin e të dytit
                }
            }
            assertTrue(iTreti != null && mundTePunoje(iTreti) && mundTePunoje(iPari));
            iTreti.close();
        }
    }

    @Test
    @DisplayName("Klienti që hesht (p.sh. iu ndal rrjeti) shkëputet pas afatit")
    void klientIHeshtur() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(new Konfigurimi(0, dosja, 10, 500));
             SocketIPaperpunuar i = new SocketIPaperpunuar(mjedisi)) {
            assertEquals(-1, i.lexoDeriNeFund());
        }
    }

    @Test
    @DisplayName("Pas rinisjes së serverit klienti rilidhet vetë dhe vazhdon")
    void rilidhja() throws Exception {
        Mjedisi iPari = new Mjedisi(dosja);
        int porti = iPari.serveri.porti();
        try (Klienti klienti = iPari.student(1)) {
            assertTrue(mundTePunoje(klienti));
            iPari.close();
            assertEquals("shkeputur", klienti.gjendjet.poll(10, TimeUnit.SECONDS));
            assertInstanceOf(IOException.class,
                    assertThrows(Exception.class, () -> klienti.kerko(Veprimi.LISTO_KERKESAT, null)));

            try (Mjedisi iRinisur = new Mjedisi(new Konfigurimi(porti, dosja, 50, Protokolli.KOHA_PA_AKTIVITET_MS))) {
                assertEquals("rilidhur", klienti.gjendjet.poll(15, TimeUnit.SECONDS));
                assertEquals(porti, iRinisur.serveri.porti());
                List<KerkesaPermbledhje> kerkesat = klienti.kerko(Veprimi.LISTO_KERKESAT, null);
                assertEquals(1, kerkesat.size());
            }
        }
    }

    // ------------------------------------------------------------------ ndihmëse

    private static KerkeseERe shtyrje(Map<String, String> fushat, String pershkrimi,
                                      List<DokumentMePermbajtje> dokumentet) {
        return new KerkeseERe(UUID.randomUUID(), LlojiKerkeses.SHTYRJE_PROVIMI, fushat, pershkrimi, dokumentet);
    }

    private static void refuzohet(Klienti klienti, KerkeseERe formulari) {
        refuzohet(KodiPergjigjes.E_PAVLEFSHME, () -> klienti.kerko(Veprimi.PARAQIT_KERKESE, formulari));
    }

    private static void refuzohet(KodiPergjigjes kodi, Executable veprimi) {
        GabimServeri gabimi = assertThrows(GabimServeri.class, veprimi);
        assertEquals(kodi, gabimi.kodi(), gabimi.getMessage());
    }

    private static boolean mundTePunoje(Klienti klienti) throws Exception {
        KerkesaPermbledhje k = klienti.kerko(Veprimi.PARAQIT_KERKESE, Mjedisi.vertetim());
        return k.id() > 0;
    }

    /** Socket pa klasën tonë të klientit, për të dërguar edhe gjëra që klienti i rregullt nuk i dërgon kurrë. */
    private static class SocketIPaperpunuar implements AutoCloseable {
        final Socket socket;
        final DataOutputStream dalja;
        final DataInputStream hyrja;

        SocketIPaperpunuar(Mjedisi mjedisi) throws Exception {
            socket = new Socket("localhost", mjedisi.serveri.porti());
            socket.setSoTimeout(10_000);
            dalja = new DataOutputStream(socket.getOutputStream());
            hyrja = new DataInputStream(socket.getInputStream());
            PushEvent pershendetja = (PushEvent) Protokolli.lexo(hyrja, Protokolli.MAX_KORNIZA);
            assertEquals(PushEvent.Lloji.MIRESEVINI, pershendetja.lloji());
        }

        void hyr(String username, String fjalekalimi) throws Exception {
            Protokolli.shkruaj(dalja, new Request(1, Veprimi.HYR, new Kredencialet(username, fjalekalimi)));
            assertEquals(KodiPergjigjes.OK, lexoPergjigje().kodi());
        }

        Response lexoPergjigje() throws Exception {
            while (true) {
                if (Protokolli.lexo(hyrja, Protokolli.MAX_KORNIZA) instanceof Response response) {
                    return response;
                }
            }
        }

        /** Kthen -1 kur serveri e mbyll lidhjen (rregullisht ose me RST). */
        int lexoDeriNeFund() throws IOException {
            try {
                int bajti;
                do {
                    bajti = hyrja.read();
                } while (bajti != -1);
                return bajti;
            } catch (java.net.SocketTimeoutException e) {
                return 0;
            } catch (java.net.SocketException e) {
                return -1;
            }
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }
}
