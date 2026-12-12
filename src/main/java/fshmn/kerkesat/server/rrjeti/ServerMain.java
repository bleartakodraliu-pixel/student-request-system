package fshmn.kerkesat.server.rrjeti;

import fshmn.kerkesat.common.protokolli.Protokolli;

import java.io.IOException;
import java.nio.file.Path;

/** Pika e nisjes së serverit. Argumentet (opsionale): porti dhe dosja e të dhënave. */
public final class ServerMain {

    private ServerMain() {
    }

    public static void main(String[] args) throws IOException {
        int porti = args.length > 0 ? Integer.parseInt(args[0]) : Protokolli.PORTI;
        Path dosja = Path.of(args.length > 1 ? args[1] : "data");

        Serveri serveri = new Serveri(Konfigurimi.standard(porti, dosja));
        serveri.nis();

        // Ctrl+C: mbyllje e rregullt, që punët në vazhdim të përfundojnë.
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                serveri.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }, "mbyllja"));
    }
}
