package fshmn.kerkesat.common.protokolli;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.ProtocolException;

/**
 * Formati i mesazheve në TCP. Çdo mesazh është një kornizë:
 *
 * <pre>
 * +--------------------+-------------------------------+
 * | gjatësia (4 bajta) | objekti i serializuar (n bajta)|
 * +--------------------+-------------------------------+
 * </pre>
 *
 * TCP është rrjedhë bajtash pa kufij mesazhesh, prandaj gjatësia në fillim i tregon
 * marrësit ku përfundon mesazhi.
 */
public final class Protokolli {

    public static final int PORTI = 5555;

    private static final int MB = 1024 * 1024;

    /** Para kyçjes pranohen vetëm mesazhe të vogla, që një i panjohur të mos e mbushë memorien. */
    public static final int MAX_PARA_KYCJES = 16 * 1024;
    public static final int MAX_DOKUMENTI = 5 * MB;
    public static final int MAX_DOKUMENTET_GJITHSEJ = 10 * MB;
    public static final int MAX_KORNIZA = MAX_DOKUMENTET_GJITHSEJ + MB;

    /** Klienti dërgon PING çdo 15 s; pala që nuk dëgjon asgjë për 45 s e quan lidhjen të vdekur. */
    public static final int INTERVALI_PING_MS = 15_000;
    public static final int KOHA_PA_AKTIVITET_MS = 45_000;

    /**
     * Deserializimi i Java-s mund të krijojë çfarëdo klase që ndodhet në classpath, prandaj lejohen
     * vetëm klasat e protokollit dhe tipat bazë që ato përdorin. Çdo gjë tjetër refuzohet ("!*").
     */
    private static final ObjectInputFilter FILTRI = ObjectInputFilter.Config.createFilter(
            "maxdepth=20;maxrefs=200000;"
                    + "fshmn.kerkesat.common.**;"
                    + "java.lang.Enum;java.lang.String;java.lang.Number;java.lang.Integer;java.lang.Long;"
                    + "java.lang.Object;"
                    + "java.util.ArrayList;java.util.HashMap;java.util.LinkedHashMap;java.util.Map$Entry;"
                    + "java.util.CollSer;java.util.ImmutableCollections*;java.util.UUID;java.time.Instant;java.time.Ser;"
                    + "!*");

    private Protokolli() {
    }

    public static void shkruaj(DataOutputStream dalja, Serializable mesazhi) throws IOException {
        ByteArrayOutputStream bajtat = new ByteArrayOutputStream();
        try (ObjectOutputStream objektet = new ObjectOutputStream(bajtat)) {
            objektet.writeObject(mesazhi);
        }
        dalja.writeInt(bajtat.size());
        bajtat.writeTo(dalja);
        dalja.flush();
    }

    /**
     * Lexon një mesazh; bllokohet derisa të arrijë i tëri.
     *
     * @throws java.io.EOFException       pala tjetër e mbylli lidhjen
     * @throws ProtocolException          gjatësi e palejuar; rrjedha nuk mund të vazhdojë
     * @throws MesazhIPavlefshemException përmbajtje e pavlefshme; rrjedha mund të vazhdojë
     */
    public static Object lexo(DataInputStream hyrja, int madhesiaMaksimale)
            throws IOException, MesazhIPavlefshemException {
        int gjatesia = hyrja.readInt();
        if (gjatesia <= 0 || gjatesia > madhesiaMaksimale) {
            throw new ProtocolException("Gjatësi e palejuar e mesazhit: " + gjatesia);
        }
        byte[] bajtat = new byte[gjatesia];
        hyrja.readFully(bajtat);

        try (ObjectInputStream objektet = new ObjectInputStream(new ByteArrayInputStream(bajtat))) {
            objektet.setObjectInputFilter(FILTRI);
            return objektet.readObject();
        } catch (IOException | ClassNotFoundException | RuntimeException e) {
            throw new MesazhIPavlefshemException("Mesazhi nuk mund të lexohet", e);
        }
    }
}
