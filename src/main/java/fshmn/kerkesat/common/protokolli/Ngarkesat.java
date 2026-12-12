package fshmn.kerkesat.common.protokolli;

import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;
import fshmn.kerkesat.common.modeli.LlojiKerkeses;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Të dhënat (payload) që klienti i dërgon bashkë me secilin {@link Veprimi}. */
public final class Ngarkesat {

    private Ngarkesat() {
    }

    public record Kredencialet(String username, String fjalekalimi) implements Serializable {
        /** Që fjalëkalimi të mos përfundojë rastësisht në log. */
        @Override
        public String toString() {
            return "Kredencialet[" + username + "]";
        }
    }

    /**
     * @param kodiKlientit krijohet një herë nga klienti për çdo formular. Nëse lidhja këputet para se të
     *                     vijë përgjigjja dhe klienti e ridërgon formularin, serveri e njeh kodin dhe
     *                     nuk krijon kërkesë të dyfishtë.
     */
    public record KerkeseERe(
            UUID kodiKlientit,
            LlojiKerkeses lloji,
            Map<String, String> fushat,
            String pershkrimi,
            List<DokumentMePermbajtje> dokumentet) implements Serializable {
    }

    /**
     * @param versioni versioni i kërkesës që klienti po e sheh në ekran
     * @param teksti   rekomandimi, arsyetimi ose çka kërkohet të plotësohet (sipas veprimit)
     */
    public record NdryshimStatusi(long kerkesaId, int versioni, String teksti) implements Serializable {
    }

    /** Përgjigjja e studentit kur administrata ka kërkuar plotësim. */
    public record Plotesimi(
            long kerkesaId,
            int versioni,
            String teksti,
            List<DokumentMePermbajtje> dokumentet) implements Serializable {
    }

    public record MesazhIRi(long kerkesaId, String teksti) implements Serializable {
    }
}
