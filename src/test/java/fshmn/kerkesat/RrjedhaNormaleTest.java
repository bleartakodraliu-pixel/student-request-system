package fshmn.kerkesat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fshmn.kerkesat.Mjedisi.Klienti;
import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;
import fshmn.kerkesat.common.modeli.KerkesaDetaje;
import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.Njoftimi;
import fshmn.kerkesat.common.modeli.Statusi;
import fshmn.kerkesat.common.modeli.ZeriHistorikut;
import fshmn.kerkesat.common.protokolli.Ngarkesat.KerkeseERe;
import fshmn.kerkesat.common.protokolli.Ngarkesat.MesazhIRi;
import fshmn.kerkesat.common.protokolli.Ngarkesat.NdryshimStatusi;
import fshmn.kerkesat.common.protokolli.Ngarkesat.Plotesimi;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.common.protokolli.Veprimi;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

@DisplayName("Skenari normal")
class RrjedhaNormaleTest {

    @TempDir
    Path dosja;

    @Test
    @DisplayName("Studenti -> Administrata -> Përgjegjësi -> Vendimi -> Njoftimi")
    void procesiIPlote() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(dosja);
             Klienti studenti = mjedisi.student(1);
             Klienti admini = mjedisi.admin(1);
             Klienti pergjegjesi = mjedisi.pergjegjes(1)) {

            KerkeseERe formulari = Mjedisi.vertetim();
            KerkesaPermbledhje k = studenti.kerko(Veprimi.PARAQIT_KERKESE, formulari);
            assertEquals(Statusi.PARAQITUR, k.statusi());

            // Administrata e sheh në kohë reale, pa e rifreskuar listën.
            KerkesaPermbledhje tekAdmini = admini.prit(PushEvent.Lloji.KERKESA_NDRYSHOI);
            assertEquals(k.id(), tekAdmini.id());

            k = admini.kerko(Veprimi.MERR_NE_SHQYRTIM, new NdryshimStatusi(k.id(), k.versioni(), ""));
            admini.kerko(Veprimi.DERGO_MESAZH, new MesazhIRi(k.id(), "Për cilën bursë është?"));
            studenti.kerko(Veprimi.DERGO_MESAZH, new MesazhIRi(k.id(), "Bursa komunale."));
            k = admini.kerko(Veprimi.KERKO_PLOTESIM, new NdryshimStatusi(k.id(), k.versioni(), "Mungon vërtetimi."));
            k = studenti.kerko(Veprimi.PLOTESO_KERKESEN, new Plotesimi(k.id(), k.versioni(), "E bashkëngjita.",
                    List.of(Mjedisi.pdf("vertetimi.pdf"))));
            assertEquals(Statusi.NE_SHQYRTIM, k.statusi());
            k = admini.kerko(Veprimi.DERGO_TE_PERGJEGJESI, new NdryshimStatusi(k.id(), k.versioni(), "I rregullt."));
            k = pergjegjesi.kerko(Veprimi.APROVO, new NdryshimStatusi(k.id(), k.versioni(), "Plotëson kushtet."));
            assertEquals(Statusi.APROVUAR, k.statusi());

            // Njoftimi i fundit i studentit është vendimi me arsyetim.
            Njoftimi iFundit = null;
            while (iFundit == null || !iFundit.teksti().contains("APROVUA")) {
                iFundit = studenti.prit(PushEvent.Lloji.NJOFTIM_I_RI);
                assertTrue(iFundit != null, "Studenti nuk mori njoftim për vendimin");
            }
            assertTrue(iFundit.teksti().contains("Plotëson kushtet."));

            KerkesaDetaje detajet = studenti.kerko(Veprimi.MERR_DETAJET, k.id());
            assertEquals(formulari.fushat(), detajet.fushat());
            assertEquals(formulari.pershkrimi(), detajet.pershkrimi());
            assertEquals(List.of("leternjoftimi.pdf", "vertetimi.pdf"),
                    detajet.dokumentet().stream().map(d -> d.emri()).toList());
            assertEquals(List.of(Statusi.PARAQITUR, Statusi.NE_SHQYRTIM, Statusi.KERKON_PLOTESIM, Statusi.NE_SHQYRTIM,
                            Statusi.TE_PERGJEGJESI, Statusi.APROVUAR),
                    detajet.historiku().stream().filter(z -> z.lloji() == ZeriHistorikut.Lloji.STATUS)
                            .map(ZeriHistorikut::statusiRi).toList());
            assertEquals(2, detajet.historiku().stream()
                    .filter(z -> z.lloji() == ZeriHistorikut.Lloji.MESAZH).count());

            DokumentMePermbajtje shkarkuar =
                    pergjegjesi.kerko(Veprimi.SHKARKO_DOKUMENT, detajet.dokumentet().get(0).id());
            assertArrayEquals(formulari.dokumentet().get(0).permbajtja(), shkarkuar.permbajtja());
        }
    }

    @Test
    @DisplayName("Studenti që nuk është i lidhur e gjen vendimin kur kyçet, edhe pas rinisjes së serverit")
    void njoftimiPretStudentin() throws Exception {
        long id;
        try (Mjedisi mjedisi = new Mjedisi(dosja)) {
            KerkesaPermbledhje k;
            try (Klienti studenti = mjedisi.student(1)) {
                k = studenti.kerko(Veprimi.PARAQIT_KERKESE, Mjedisi.vertetim());
            }
            try (Klienti admini = mjedisi.admin(1); Klienti pergjegjesi = mjedisi.pergjegjes(1)) {
                k = admini.kerko(Veprimi.MERR_NE_SHQYRTIM, new NdryshimStatusi(k.id(), k.versioni(), ""));
                k = admini.kerko(Veprimi.DERGO_TE_PERGJEGJESI, new NdryshimStatusi(k.id(), k.versioni(), "Shih."));
                k = pergjegjesi.kerko(Veprimi.REFUZO, new NdryshimStatusi(k.id(), k.versioni(), "Jashtë afatit."));
            }
            id = k.id();
        }
        try (Mjedisi iRinisur = new Mjedisi(dosja); Klienti studenti = iRinisur.student(1)) {
            List<KerkesaPermbledhje> kerkesat = studenti.kerko(Veprimi.LISTO_KERKESAT, null);
            assertEquals(List.of(Statusi.REFUZUAR), kerkesat.stream().map(KerkesaPermbledhje::statusi).toList());

            List<Njoftimi> njoftimet = studenti.kerko(Veprimi.LISTO_NJOFTIMET, null);
            Njoftimi vendimi = njoftimet.get(0);
            assertEquals(id, vendimi.kerkesaId());
            assertTrue(vendimi.teksti().contains("REFUZUA") && vendimi.teksti().contains("Jashtë afatit."));

            // Shënohen vetëm deri te ai që është parë.
            studenti.kerko(Veprimi.SHENO_NJOFTIMET_LEXUAR, njoftimet.get(1).id());
            njoftimet = studenti.kerko(Veprimi.LISTO_NJOFTIMET, null);
            assertEquals(1, njoftimet.stream().filter(n -> !n.lexuar()).count());
        }
    }

    @Test
    @DisplayName("Ridërgimi i të njëjtit formular nuk krijon kërkesë të dytë")
    void ridergimiNukDyfishon() throws Exception {
        try (Mjedisi mjedisi = new Mjedisi(dosja); Klienti studenti = mjedisi.student(1)) {
            KerkeseERe formulari = Mjedisi.vertetim();
            KerkesaPermbledhje ePara = studenti.kerko(Veprimi.PARAQIT_KERKESE, formulari);
            KerkesaPermbledhje eDyta = studenti.kerko(Veprimi.PARAQIT_KERKESE, formulari);

            assertEquals(ePara.id(), eDyta.id());
            assertEquals(1, mjedisi.numro("SELECT COUNT(*) FROM kerkesat"));
            assertEquals(1, mjedisi.numro("SELECT COUNT(*) FROM dokumentet"));
            assertEquals(1, dosja.resolve("dokumentet").toFile().list().length);
        }
    }
}
