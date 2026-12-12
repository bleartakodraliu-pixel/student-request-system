package fshmn.kerkesat.server.logjika;

import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;
import fshmn.kerkesat.common.modeli.KerkesaDetaje;
import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.Njoftimi;
import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.modeli.Roli;
import fshmn.kerkesat.common.modeli.Statusi;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.common.protokolli.Ngarkesat.KerkeseERe;
import fshmn.kerkesat.common.protokolli.Ngarkesat.MesazhIRi;
import fshmn.kerkesat.common.protokolli.Ngarkesat.NdryshimStatusi;
import fshmn.kerkesat.common.protokolli.Ngarkesat.Plotesimi;
import fshmn.kerkesat.common.protokolli.PushEvent;
import fshmn.kerkesat.server.db.Databaza;
import fshmn.kerkesat.server.db.KerkesaDao;
import fshmn.kerkesat.server.db.KerkesaDao.DokumentIRuajtur;
import fshmn.kerkesat.server.db.KerkesaDao.VendiDokumentit;
import fshmn.kerkesat.server.db.NjoftimiDao;
import fshmn.kerkesat.server.db.PerdoruesiDao;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Rregullat e biznesit për kërkesat.
 *
 * <p>Mbrojtja nga ndryshimet e njëkohshme të statusit ka tri shtresa:
 * <ol>
 *   <li>kyçi i kërkesës ({@link KycatEKerkesave}) i rendit veprimet mbi të njëjtën kërkesë dhe njoftimet e tyre;</li>
 *   <li>transaksioni dhe {@code versioni} e refuzojnë vendimin e marrë mbi gjendje të vjetruar;</li>
 *   <li>çelësi primar i tabelës {@code vendimet} nuk lejon dy vendime as në rast gabimi në kod.</li>
 * </ol>
 */
public class KerkesaService {

    private final Databaza databaza;
    private final KerkesaDao kerkesat;
    private final NjoftimiDao njoftimet;
    private final PerdoruesiDao perdoruesit;
    private final DepoDokumenteve depo;
    private final Transmetuesi transmetuesi;
    private final KycatEKerkesave kycat = new KycatEKerkesave();

    public KerkesaService(Databaza databaza, KerkesaDao kerkesat, NjoftimiDao njoftimet, PerdoruesiDao perdoruesit,
                          DepoDokumenteve depo, Transmetuesi transmetuesi) {
        this.databaza = databaza;
        this.kerkesat = kerkesat;
        this.njoftimet = njoftimet;
        this.perdoruesit = perdoruesit;
        this.depo = depo;
        this.transmetuesi = transmetuesi;
    }

    /** Rezultati i një transaksioni: gjendja e re dhe njoftimet që duhen dërguar pas COMMIT-it. */
    private record Ndryshimi(KerkesaPermbledhje kerkesa, Map<Long, Njoftimi> njoftimet) {
    }

    // ------------------------------------------------------------------ studenti

    public KerkesaPermbledhje paraqit(PerdoruesiInfo studenti, KerkeseERe eRe) {
        Validimi.kerkesen(eRe);
        List<DokumentIRuajtur> dokumentet = depo.ruaj(eRe.dokumentet());
        Ndryshimi ndryshimi;
        try {
            ndryshimi = databaza.neTransaksion(lidhja -> {
                Optional<KerkesaPermbledhje> ekzistuese = kerkesat.gjejMeKod(lidhja, eRe.kodiKlientit());
                if (ekzistuese.isPresent()) {
                    // Ridërgim pas një shkëputjeje: kthehet kërkesa e parë, kopjet e dokumenteve hiqen.
                    depo.fshi(dokumentet);
                    return eParaqiturMeHeret(studenti, ekzistuese.get());
                }
                Instant tani = Instant.now();
                long id = kerkesat.shto(lidhja, studenti.id(), eRe, tani);
                kerkesat.shtoDokumentet(lidhja, id, dokumentet, tani);
                kerkesat.shtoNeHistorik(lidhja, id, studenti.id(), Statusi.PARAQITUR, "Kërkesa u paraqit.", tani);
                Map<Long, Njoftimi> teRejat = njofto(lidhja, perdoruesit.idMeRol(lidhja, Roli.ADMINISTRATE), id,
                        "Kërkesë e re #" + id + " nga " + studenti.emriPlote() + ": " + eRe.lloji().etiketa(), tani);
                return new Ndryshimi(merr(lidhja, id), teRejat);
            });
        } catch (RuntimeException e) {
            depo.fshi(dokumentet);
            throw e;
        }
        transmeto(ndryshimi);
        return ndryshimi.kerkesa();
    }

    private static Ndryshimi eParaqiturMeHeret(PerdoruesiInfo studenti, KerkesaPermbledhje ekzistuese) {
        if (ekzistuese.studentiId() != studenti.id()) {
            throw new GabimBiznesi(KodiPergjigjes.KONFLIKT, "Ky kod i formularit është përdorur.");
        }
        return new Ndryshimi(ekzistuese, Map.of());
    }

    public KerkesaPermbledhje ploteso(PerdoruesiInfo studenti, Plotesimi plotesimi) {
        Validimi.tekstin("Përgjigjja", plotesimi.teksti());
        Validimi.dokumentet(plotesimi.dokumentet());
        List<DokumentIRuajtur> dokumentet = depo.ruaj(plotesimi.dokumentet());
        try {
            return kalo(Kalimi.PLOTESO, studenti, plotesimi.kerkesaId(), plotesimi.versioni(), plotesimi.teksti(),
                    dokumentet);
        } catch (RuntimeException e) {
            depo.fshi(dokumentet);
            throw e;
        }
    }

    // ------------------------------------------------------------------ administrata

    public KerkesaPermbledhje merrNeShqyrtim(PerdoruesiInfo administratori, NdryshimStatusi ndryshimi) {
        return kalo(Kalimi.MERR_NE_SHQYRTIM, administratori, ndryshimi.kerkesaId(), ndryshimi.versioni(),
                "Kërkesa u mor në shqyrtim.", List.of());
    }

    public KerkesaPermbledhje kerkoPlotesim(PerdoruesiInfo administratori, NdryshimStatusi ndryshimi) {
        Validimi.tekstin("Përshkrimi i plotësimit", ndryshimi.teksti());
        return kalo(Kalimi.KERKO_PLOTESIM, administratori, ndryshimi.kerkesaId(), ndryshimi.versioni(),
                ndryshimi.teksti(), List.of());
    }

    public KerkesaPermbledhje dergoTePergjegjesi(PerdoruesiInfo administratori, NdryshimStatusi ndryshimi) {
        Validimi.tekstin("Rekomandimi", ndryshimi.teksti());
        return kalo(Kalimi.DERGO_TE_PERGJEGJESI, administratori, ndryshimi.kerkesaId(), ndryshimi.versioni(),
                ndryshimi.teksti(), List.of());
    }

    // ------------------------------------------------------------------ përgjegjësi

    public KerkesaPermbledhje aprovo(PerdoruesiInfo pergjegjesi, NdryshimStatusi ndryshimi) {
        return vendos(Kalimi.APROVO, pergjegjesi, ndryshimi);
    }

    public KerkesaPermbledhje refuzo(PerdoruesiInfo pergjegjesi, NdryshimStatusi ndryshimi) {
        return vendos(Kalimi.REFUZO, pergjegjesi, ndryshimi);
    }

    private KerkesaPermbledhje vendos(Kalimi vendimi, PerdoruesiInfo pergjegjesi, NdryshimStatusi ndryshimi) {
        Validimi.tekstin("Arsyetimi", ndryshimi.teksti());
        return kalo(vendimi, pergjegjesi, ndryshimi.kerkesaId(), ndryshimi.versioni(), ndryshimi.teksti(), List.of());
    }

    // ------------------------------------------------------------------ ndryshimi i statusit (pjesa kritike)

    /** I vetmi vend në program ku ndryshon statusi i një kërkese ekzistuese. */
    private KerkesaPermbledhje kalo(Kalimi kalimi, PerdoruesiInfo kush, long id, int versioni, String teksti,
                                    List<DokumentIRuajtur> dokumentet) {
        return kycat.meKyc(id, () -> {
            Ndryshimi ndryshimi = databaza.neTransaksion(lidhja -> {
                KerkesaPermbledhje kerkesa = merrNeseLejohet(lidhja, kush, id);
                kontrolloKalimin(kalimi, kush, kerkesa, versioni);

                Instant tani = Instant.now();
                long administratori =
                        kalimi == Kalimi.MERR_NE_SHQYRTIM ? kush.id() : kerkesa.administratoriId();
                if (!kerkesat.ndryshoStatusin(lidhja, id, versioni, kalimi.ne, administratori, tani)) {
                    throw konflikt(kerkesa);
                }
                if (kalimi.ne.eshtePerfundimtar()) {
                    kerkesat.shtoVendimin(lidhja, id, kush.id(), kalimi.ne, teksti, tani);
                }
                kerkesat.shtoDokumentet(lidhja, id, dokumentet, tani);
                kerkesat.shtoNeHistorik(lidhja, id, kush.id(), kalimi.ne, teksti, tani);

                KerkesaPermbledhje eRe = merr(lidhja, id);
                return new Ndryshimi(eRe, njofto(lidhja, marresit(lidhja, kalimi, eRe), id,
                        tekstiINjoftimit(kalimi, eRe, teksti), tani));
            });
            // Pas COMMIT-it, por ende me kyç: klientët i marrin ndryshimet me radhën në të cilën ndodhën.
            transmeto(ndryshimi);
            return ndryshimi.kerkesa();
        });
    }

    private static void kontrolloKalimin(Kalimi kalimi, PerdoruesiInfo kush, KerkesaPermbledhje kerkesa,
                                         int versioni) {
        if (kerkesa.versioni() != versioni) {
            throw konflikt(kerkesa);
        }
        if (kerkesa.statusi() != kalimi.nga) {
            throw new GabimBiznesi(KodiPergjigjes.E_PAVLEFSHME,
                    "Veprimi nuk lejohet: kërkesa është në statusin \"" + kerkesa.statusi().etiketa() + "\".");
        }
        boolean eshteMarreNgaTjeter = kush.roli() == Roli.ADMINISTRATE
                && kalimi != Kalimi.MERR_NE_SHQYRTIM
                && kerkesa.administratoriId() != kush.id();
        if (eshteMarreNgaTjeter) {
            throw new GabimBiznesi(KodiPergjigjes.E_PAAUTORIZUAR,
                    "Kërkesën e ka në shqyrtim " + kerkesa.administratoriEmri() + ".");
        }
    }

    private static GabimBiznesi konflikt(KerkesaPermbledhje kerkesa) {
        return new GabimBiznesi(KodiPergjigjes.KONFLIKT, "Kërkesa #" + kerkesa.id()
                + " u ndryshua ndërkohë nga dikush tjetër. Statusi tani: \"" + kerkesa.statusi().etiketa() + "\".");
    }

    // ------------------------------------------------------------------ mesazhet

    public KerkesaPermbledhje dergoMesazh(PerdoruesiInfo kush, MesazhIRi mesazhi) {
        Validimi.tekstin("Mesazhi", mesazhi.teksti());
        long id = mesazhi.kerkesaId();
        return kycat.meKyc(id, () -> {
            Ndryshimi ndryshimi = databaza.neTransaksion(lidhja -> {
                KerkesaPermbledhje kerkesa = merrNeseLejohet(lidhja, kush, id);
                if (kerkesa.statusi().eshtePerfundimtar()) {
                    throw new GabimBiznesi(KodiPergjigjes.E_PAVLEFSHME,
                            "Kërkesa është mbyllur; nuk mund të dërgohen mesazhe të reja.");
                }
                Instant tani = Instant.now();
                kerkesat.shtoNeHistorik(lidhja, id, kush.id(), null, mesazhi.teksti(), tani);
                List<Long> marresit = kush.roli() == Roli.STUDENT
                        ? administratoret(lidhja, kerkesa) : List.of(kerkesa.studentiId());
                return new Ndryshimi(kerkesa, njofto(lidhja, marresit, id,
                        "Mesazh i ri për kërkesën #" + id + " nga " + kush.emriPlote() + ": " + mesazhi.teksti(),
                        tani));
            });
            transmeto(ndryshimi);
            return ndryshimi.kerkesa();
        });
    }

    // ------------------------------------------------------------------ leximet

    public ArrayList<KerkesaPermbledhje> listo(PerdoruesiInfo kush) {
        List<KerkesaPermbledhje> lista = databaza.lexo(lidhja -> kush.roli() == Roli.STUDENT
                ? kerkesat.eStudentit(lidhja, kush.id()) : kerkesat.teGjitha(lidhja));
        lista.removeIf(kerkesa -> !Autorizimi.mundTaShohe(kush, kerkesa));
        return new ArrayList<>(lista);
    }

    public KerkesaDetaje detajet(PerdoruesiInfo kush, long id) {
        return databaza.lexo(lidhja -> new KerkesaDetaje(
                merrNeseLejohet(lidhja, kush, id),
                kerkesat.fushat(lidhja, id),
                kerkesat.pershkrimi(lidhja, id),
                kerkesat.dokumentet(lidhja, id),
                kerkesat.historiku(lidhja, id)));
    }

    public DokumentMePermbajtje shkarko(PerdoruesiInfo kush, long dokumentiId) {
        DokumentIRuajtur dokumenti = databaza.lexo(lidhja -> {
            VendiDokumentit vendi = kerkesat.gjejDokumentin(lidhja, dokumentiId)
                    .orElseThrow(() -> new GabimBiznesi(KodiPergjigjes.NUK_U_GJET, "Dokumenti nuk u gjet."));
            merrNeseLejohet(lidhja, kush, vendi.kerkesaId());
            return vendi.dokumenti();
        });
        return depo.lexo(dokumenti);
    }

    public ArrayList<Njoftimi> listoNjoftimet(PerdoruesiInfo kush) {
        return new ArrayList<>(databaza.lexo(lidhja -> njoftimet.ePerdoruesit(lidhja, kush.id())));
    }

    public void shenoNjoftimetTeLexuara(PerdoruesiInfo kush, long deriTeId) {
        databaza.neTransaksion(lidhja -> {
            njoftimet.shenoTeLexuara(lidhja, kush.id(), deriTeId);
            return null;
        });
    }

    // ------------------------------------------------------------------ ndihmëse

    private KerkesaPermbledhje merr(Connection lidhja, long id) throws SQLException {
        return kerkesat.gjej(lidhja, id)
                .orElseThrow(() -> new GabimBiznesi(KodiPergjigjes.NUK_U_GJET, "Kërkesa #" + id + " nuk u gjet."));
    }

    private KerkesaPermbledhje merrNeseLejohet(Connection lidhja, PerdoruesiInfo kush, long id) throws SQLException {
        KerkesaPermbledhje kerkesa = merr(lidhja, id);
        if (!Autorizimi.mundTaShohe(kush, kerkesa)) {
            throw new GabimBiznesi(KodiPergjigjes.E_PAAUTORIZUAR, "Nuk keni qasje në kërkesën #" + id + ".");
        }
        return kerkesa;
    }

    private List<Long> administratoret(Connection lidhja, KerkesaPermbledhje kerkesa) throws SQLException {
        return kerkesa.administratoriId() != 0
                ? List.of(kerkesa.administratoriId()) : perdoruesit.idMeRol(lidhja, Roli.ADMINISTRATE);
    }

    private List<Long> marresit(Connection lidhja, Kalimi kalimi, KerkesaPermbledhje kerkesa) throws SQLException {
        return switch (kalimi) {
            case MERR_NE_SHQYRTIM, KERKO_PLOTESIM -> List.of(kerkesa.studentiId());
            case PLOTESO -> List.of(kerkesa.administratoriId());
            case DERGO_TE_PERGJEGJESI -> {
                List<Long> teGjithe = new ArrayList<>(perdoruesit.idMeRol(lidhja, Roli.PERGJEGJES));
                teGjithe.add(kerkesa.studentiId());
                yield teGjithe;
            }
            case APROVO, REFUZO -> List.of(kerkesa.studentiId(), kerkesa.administratoriId());
        };
    }

    private static String tekstiINjoftimit(Kalimi kalimi, KerkesaPermbledhje kerkesa, String teksti) {
        String kerkesaNr = "Kërkesa #" + kerkesa.id();
        return switch (kalimi) {
            case MERR_NE_SHQYRTIM -> kerkesaNr + " u mor në shqyrtim nga " + kerkesa.administratoriEmri() + ".";
            case KERKO_PLOTESIM -> kerkesaNr + " kërkon plotësim: " + teksti;
            case PLOTESO -> kerkesaNr + " u plotësua nga " + kerkesa.studentiEmri() + ".";
            case DERGO_TE_PERGJEGJESI -> kerkesaNr + " kaloi te përgjegjësi për vendim.";
            case APROVO -> kerkesaNr + " u APROVUA. Arsyetimi: " + teksti;
            case REFUZO -> kerkesaNr + " u REFUZUA. Arsyetimi: " + teksti;
        };
    }

    /** I ruan njoftimet në databazë, që marrësi t'i gjejë edhe nëse tani nuk është i lidhur. */
    private Map<Long, Njoftimi> njofto(Connection lidhja, List<Long> marresit, long kerkesaId, String teksti,
                                       Instant koha) throws SQLException {
        Map<Long, Njoftimi> teRejat = new LinkedHashMap<>();
        for (long marresi : marresit) {
            teRejat.put(marresi, njoftimet.shto(lidhja, marresi, kerkesaId, teksti, koha));
        }
        return teRejat;
    }

    private void transmeto(Ndryshimi ndryshimi) {
        transmetuesi.dergo(new PushEvent(PushEvent.Lloji.KERKESA_NDRYSHOI, ndryshimi.kerkesa()),
                perdoruesi -> Autorizimi.mundTaShohe(perdoruesi, ndryshimi.kerkesa()));
        ndryshimi.njoftimet().forEach((marresi, njoftimi) ->
                transmetuesi.dergo(new PushEvent(PushEvent.Lloji.NJOFTIM_I_RI, njoftimi),
                        perdoruesi -> perdoruesi.id() == marresi));
    }
}
