package fshmn.kerkesat.server.rrjeti;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Log i thjeshtë në konzolë. Emri i thread-it shfaqet që të shihet cili thread e kreu punën. */
final class Regjistri {

    private static final DateTimeFormatter ORA = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private Regjistri() {
    }

    static void info(String mesazhi) {
        System.out.println(rreshti(mesazhi));
    }

    static void gabim(String mesazhi, Throwable shkaku) {
        synchronized (System.err) {   // që stack trace-et e dy thread-eve të mos përzihen
            System.err.println(rreshti(mesazhi));
            shkaku.printStackTrace(System.err);
        }
    }

    private static String rreshti(String mesazhi) {
        return String.format("%s [%-12s] %s", LocalTime.now().format(ORA), Thread.currentThread().getName(), mesazhi);
    }
}
