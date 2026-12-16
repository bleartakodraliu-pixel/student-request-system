package fshmn.kerkesat.server.logjika;

import java.util.ArrayList;
import java.util.List;

import fshmn.kerkesat.common.modeli.Roli;
import fshmn.kerkesat.server.db.Databaza;
import fshmn.kerkesat.server.db.PerdoruesiDao;

/** Përdoruesit e testimit: 10 studentë, 3 zyrtarë të administratës dhe 2 përgjegjës (emra të trilluar). */

//Klasa TeDhenatDemo shërben për krijimin e përdoruesve demonstrues në databazë, 
// në mënyrë që gjatë testimit të sistemit të kemi studentë, zyrtarë të administratës dhe përgjegjës.
public class TeDhenatDemo {

    private static final String[] STUDENTET = {
            "Arta Krasniqi", "Besnik Gashi", "Drita Berisha", "Endrit Hoxha", "Fjolla Morina",
            "Gent Shala", "Hana Bytyqi", "Ilir Rexhepi", "Jeta Kelmendi", "Kushtrim Zeqiri"};

    private final Databaza databaza;
    private final PerdoruesiDao perdoruesit;

    public TeDhenatDemo(Databaza databaza, PerdoruesiDao perdoruesit) {
        this.databaza = databaza;
        this.perdoruesit = perdoruesit;
    }

    public void shtoNeseEshteBosh() {
        if (databaza.lexo(perdoruesit::kaPerdorues)) {
            return;
        }
        List<Llogaria> llogarite = new ArrayList<>();
        for (int i = 0; i < STUDENTET.length; i++) {
            llogarite.add(new Llogaria("student" + (i + 1), STUDENTET[i], Roli.STUDENT, "Student123!"));
        }
        llogarite.add(new Llogaria("admin1", "Lule Osmani", Roli.ADMINISTRATE, "Admin123!"));
        llogarite.add(new Llogaria("admin2", "Mentor Ahmeti", Roli.ADMINISTRATE, "Admin123!"));
        llogarite.add(new Llogaria("admin3", "Nora Sadiku", Roli.ADMINISTRATE, "Admin123!"));
        llogarite.add(new Llogaria("pergjegjes1", "Orhan Maliqi", Roli.PERGJEGJES, "Pergjegjes123!"));
        llogarite.add(new Llogaria("pergjegjes2", "Teuta Jashari", Roli.PERGJEGJES, "Pergjegjes123!"));

        // PBKDF2 është i ngadalshëm me qëllim, prandaj hash-et llogariten paralelisht dhe para transaksionit.
        List<String> hashet = llogarite.parallelStream().map(l -> Fjalekalimet.hash(l.fjalekalimi())).toList();
        databaza.neTransaksion(lidhja -> {
            for (int i = 0; i < llogarite.size(); i++) {
                Llogaria l = llogarite.get(i);
                perdoruesit.shto(lidhja, l.username(), l.emri(), l.roli(), hashet.get(i));
            }
            return null;
        });
    }

    private record Llogaria(String username, String emri, Roli roli, String fjalekalimi) {
    }
}
