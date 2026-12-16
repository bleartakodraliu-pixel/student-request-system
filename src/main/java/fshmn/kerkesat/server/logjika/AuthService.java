package fshmn.kerkesat.server.logjika;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import fshmn.kerkesat.common.modeli.PerdoruesiInfo;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.common.protokolli.Ngarkesat.Kredencialet;
import fshmn.kerkesat.server.db.Databaza;
import fshmn.kerkesat.server.db.PerdoruesiDao;
import fshmn.kerkesat.server.db.PerdoruesiDao.PerdoruesiMeHash;

/** Autentikimi i përdoruesve dhe bllokimi i përkohshëm pas shumë tentimeve të gabuara. */
//Klasa AuthService merret me autentikimin e përdoruesve, pra kontrollon nëse username-i dhe fjalëkalimi janë të sakta. 
// Gjithashtu, për arsye sigurie, nëse përdoruesi bën 5 tentativa të gabuara, llogaria bllokohet për një minutë.
public class AuthService {

    private static final int MAX_TENTIME = 5;
    private static final Duration BLLOKIMI = Duration.ofMinutes(1);
    /** Përdoret kur username nuk ekziston, që përgjigjja të zgjasë njësoj si për një përdorues të vërtetë. */
    private static final String HASH_I_RREME = Fjalekalimet.hash("nuk-ekziston");

    private record Tentimet(int deshtimet, Instant bllokuarDeri) {
    }

    private final Databaza databaza;
    private final PerdoruesiDao perdoruesit;
    private final ConcurrentHashMap<Long, Tentimet> tentimet = new ConcurrentHashMap<>();

    public AuthService(Databaza databaza, PerdoruesiDao perdoruesit) {
        this.databaza = databaza;
        this.perdoruesit = perdoruesit;
    }

    public PerdoruesiInfo hyr(Kredencialet kredencialet) {
        if (kredencialet.username() == null || kredencialet.fjalekalimi() == null) {
            throw kredencialeTeGabuara();
        }
        Optional<PerdoruesiMeHash> gjetur =
                databaza.lexo(lidhja -> perdoruesit.gjej(lidhja, kredencialet.username().trim()));
        boolean sakte = Fjalekalimet.perputhet(
                kredencialet.fjalekalimi(), gjetur.map(PerdoruesiMeHash::hash).orElse(HASH_I_RREME));
        if (gjetur.isEmpty()) {
            throw kredencialeTeGabuara();
        }

        PerdoruesiInfo info = gjetur.get().info();
        if (eshteBllokuar(info.id())) {
            throw kredencialeTeGabuara();
        }
        if (!sakte) {
            regjistroDeshtimin(info.id());
            throw kredencialeTeGabuara();
        }
        tentimet.remove(info.id());
        return info;
    }

    private boolean eshteBllokuar(long perdoruesiId) {
        Tentimet t = tentimet.get(perdoruesiId);
        return t != null && t.bllokuarDeri() != null && Instant.now().isBefore(t.bllokuarDeri());
    }

    /** compute() është atomik: dy tentime të njëkohshme nuk mund ta humbin numërimin e njëra-tjetrës. */
    private void regjistroDeshtimin(long perdoruesiId) {
        tentimet.compute(perdoruesiId, (id, t) -> {
            int deshtimet = (t == null || t.bllokuarDeri() != null) ? 1 : t.deshtimet() + 1;
            return new Tentimet(deshtimet, deshtimet >= MAX_TENTIME ? Instant.now().plus(BLLOKIMI) : null);
        });
    }

    /** I njëjti mesazh në çdo rast, që të mos zbulohet cilët username ekzistojnë. */
    private static GabimBiznesi kredencialeTeGabuara() {
        return new GabimBiznesi(KodiPergjigjes.JO_I_KYCUR,
                "Username ose fjalëkalimi është i gabuar. Pas " + MAX_TENTIME
                        + " tentimeve të gabuara llogaria bllokohet për një minutë.");
    }
}
