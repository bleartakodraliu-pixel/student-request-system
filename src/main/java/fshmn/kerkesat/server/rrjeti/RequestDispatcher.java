package fshmn.kerkesat.server.rrjeti;

import fshmn.kerkesat.common.modeli.KerkesaPermbledhje;
import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.common.protokolli.Ngarkesat.KerkeseERe;
import fshmn.kerkesat.common.protokolli.Ngarkesat.Kredencialet;
import fshmn.kerkesat.common.protokolli.Ngarkesat.MesazhIRi;
import fshmn.kerkesat.common.protokolli.Ngarkesat.NdryshimStatusi;
import fshmn.kerkesat.common.protokolli.Ngarkesat.Plotesimi;
import fshmn.kerkesat.common.protokolli.Request;
import fshmn.kerkesat.common.protokolli.Response;
import fshmn.kerkesat.common.protokolli.Veprimi;
import fshmn.kerkesat.server.db.AuditimiDao;
import fshmn.kerkesat.server.db.Databaza;
import fshmn.kerkesat.server.logjika.AuthService;
import fshmn.kerkesat.server.logjika.Autorizimi;
import fshmn.kerkesat.server.logjika.GabimBiznesi;
import fshmn.kerkesat.server.logjika.KerkesaService;

import java.io.Serializable;

/**
 * E lidh protokollin me logjikën: kontrollon rolin, thërret shërbimin përkatës, e kthen rezultatin ose
 * gabimin si {@link Response} dhe e shënon operacionin në auditim.
 */
class RequestDispatcher {

    private final AuthService autentikimi;
    private final KerkesaService kerkesat;
    private final Databaza databaza;
    private final AuditimiDao auditimi;

    RequestDispatcher(AuthService autentikimi, KerkesaService kerkesat, Databaza databaza, AuditimiDao auditimi) {
        this.autentikimi = autentikimi;
        this.kerkesat = kerkesat;
        this.databaza = databaza;
        this.auditimi = auditimi;
    }

    Response trajto(ClientHandler klienti, Request request) {
        Response pergjigjja;
        try {
            pergjigjja = Response.ok(request.nr(), kryej(klienti, request));
        } catch (GabimBiznesi e) {
            pergjigjja = Response.gabim(request.nr(), e.kodi(), e.getMessage());
        } catch (RuntimeException e) {
            // Klientit nuk i tregohen hollësitë e brendshme; ato shkojnë vetëm në log.
            Regjistri.gabim("Dështoi " + request.veprimi(), e);
            pergjigjja = Response.gabim(request.nr(), KodiPergjigjes.GABIM_SERVERI,
                    "Ndodhi një gabim në server. Provoni përsëri.");
        }
        auditoNeseDuhet(klienti, request, pergjigjja);
        return pergjigjja;
    }

    private Serializable kryej(ClientHandler klienti, Request request) {
        if (request.veprimi() == Veprimi.HYR) {
            return hyr(klienti, teDhenat(request, Kredencialet.class));
        }
        PerdoruesiInfo kush = klienti.perdoruesi();
        Autorizimi.kontrolloRolin(kush, request.veprimi());

        return switch (request.veprimi()) {
            case HYR -> throw new AssertionError("trajtohet më lart");
            case PING -> null;
            case LISTO_KERKESAT -> kerkesat.listo(kush);
            case MERR_DETAJET -> kerkesat.detajet(kush, teDhenat(request, Long.class));
            case PARAQIT_KERKESE -> kerkesat.paraqit(kush, teDhenat(request, KerkeseERe.class));
            case MERR_NE_SHQYRTIM -> kerkesat.merrNeShqyrtim(kush, teDhenat(request, NdryshimStatusi.class));
            case KERKO_PLOTESIM -> kerkesat.kerkoPlotesim(kush, teDhenat(request, NdryshimStatusi.class));
            case PLOTESO_KERKESEN -> kerkesat.ploteso(kush, teDhenat(request, Plotesimi.class));
            case DERGO_TE_PERGJEGJESI -> kerkesat.dergoTePergjegjesi(kush, teDhenat(request, NdryshimStatusi.class));
            case APROVO -> kerkesat.aprovo(kush, teDhenat(request, NdryshimStatusi.class));
            case REFUZO -> kerkesat.refuzo(kush, teDhenat(request, NdryshimStatusi.class));
            case DERGO_MESAZH -> kerkesat.dergoMesazh(kush, teDhenat(request, MesazhIRi.class));
            case SHKARKO_DOKUMENT -> kerkesat.shkarko(kush, teDhenat(request, Long.class));
            case LISTO_NJOFTIMET -> kerkesat.listoNjoftimet(kush);
            case SHENO_NJOFTIMET_LEXUAR -> {
                kerkesat.shenoNjoftimetTeLexuara(kush, teDhenat(request, Long.class));
                yield null;
            }
        };
    }

    private PerdoruesiInfo hyr(ClientHandler klienti, Kredencialet kredencialet) {
        if (klienti.perdoruesi() != null) {
            throw new GabimBiznesi(KodiPergjigjes.E_PAVLEFSHME, "Kjo lidhje është e kyçur tashmë.");
        }
        PerdoruesiInfo info = autentikimi.hyr(kredencialet);
        klienti.kycur(info);
        return info;
    }

    private static <T> T teDhenat(Request request, Class<T> tipi) {
        if (!tipi.isInstance(request.teDhenat())) {
            throw new GabimBiznesi(KodiPergjigjes.E_PAVLEFSHME,
                    "Të dhënat nuk i përgjigjen veprimit " + request.veprimi() + ".");
        }
        return tipi.cast(request.teDhenat());
    }

    /** Auditohen kyçjet, ndryshimet dhe shkarkimet; nga leximet e zakonshme vetëm ato të refuzuara. */
    private void auditoNeseDuhet(ClientHandler klienti, Request request, Response pergjigjja) {
        boolean eRendesishme = switch (request.veprimi()) {
            case PING, LISTO_KERKESAT, MERR_DETAJET, LISTO_NJOFTIMET, SHENO_NJOFTIMET_LEXUAR ->
                    pergjigjja.kodi() != KodiPergjigjes.OK;
            default -> true;
        };
        if (!eRendesishme) {
            return;
        }
        String kush = klienti.perdoruesi() != null ? klienti.perdoruesi().username() : "(i pakyçur)";
        String detaje = pershkruaj(request, pergjigjja);
        Regjistri.info(kush + " " + request.veprimi() + " -> " + pergjigjja.kodi() + " " + detaje);
        try {
            databaza.neTransaksion(lidhja -> {
                auditimi.shto(lidhja, kush, klienti.adresa(), request.veprimi().name(),
                        pergjigjja.kodi().name(), detaje);
                return null;
            });
        } catch (RuntimeException e) {
            // Veprimi tashmë ka përfunduar; klienti duhet ta marrë përgjigjen e vërtetë.
            Regjistri.gabim("Auditimi nuk u ruajt", e);
        }
    }

    private static String pershkruaj(Request request, Response pergjigjja) {
        String objekti = "";
        if (pergjigjja.teDhenat() instanceof KerkesaPermbledhje kerkesa) {
            objekti = "kërkesa #" + kerkesa.id();
        } else if (request.teDhenat() instanceof NdryshimStatusi ndryshimi) {
            objekti = "kërkesa #" + ndryshimi.kerkesaId();
        } else if (request.teDhenat() instanceof Plotesimi plotesimi) {
            objekti = "kërkesa #" + plotesimi.kerkesaId();
        } else if (request.teDhenat() instanceof MesazhIRi mesazhi) {
            objekti = "kërkesa #" + mesazhi.kerkesaId();
        } else if (request.teDhenat() instanceof Long id) {
            objekti = "id " + id;
        } else if (request.teDhenat() instanceof Kredencialet kredencialet) {
            objekti = "username " + kredencialet.username();
        }
        return pergjigjja.mesazhi() == null ? objekti : objekti + " | " + pergjigjja.mesazhi();
    }
}
