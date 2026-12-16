package fshmn.kerkesat.server.logjika;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Ruajtja e fjalëkalimeve me PBKDF2: në databazë ruhet vetëm hash-i me salt të rastësishëm, kurrë vetë fjalëkalimi.
 * Formati: iteracionet:salt:hash
 */

//Klasa Fjalekalimet merret me sigurinë e fjalëkalimeve. Ajo përdor algoritmin PBKDF2 për t'i kthyer fjalëkalimet në hash.
//  Në databazë ruhet vetëm hash-i dhe jo fjalëkalimi origjinal, në mënyrë që fjalëkalimet të mbrohen.
public final class Fjalekalimet {

    private static final int ITERACIONET = 120_000;
    private static final int BITAT = 256;
    private static final SecureRandom RASTESIA = new SecureRandom();

    private Fjalekalimet() {
    }

    public static String hash(String fjalekalimi) {
        byte[] salt = new byte[16];
        RASTESIA.nextBytes(salt);
        Base64.Encoder base64 = Base64.getEncoder();
        return ITERACIONET + ":" + base64.encodeToString(salt) + ":"
                + base64.encodeToString(llogarit(fjalekalimi, salt, ITERACIONET));
    }

    public static boolean perputhet(String fjalekalimi, String hashIRuajtur) {
        String[] pjeset = hashIRuajtur.split(":");
        byte[] salt = Base64.getDecoder().decode(pjeset[1]);
        byte[] pritet = Base64.getDecoder().decode(pjeset[2]);
        byte[] llogaritur = llogarit(fjalekalimi, salt, Integer.parseInt(pjeset[0]));
        // isEqual krahason në kohë konstante, që koha e përgjigjes të mos tregojë sa bajta u qëlluan.
        return MessageDigest.isEqual(pritet, llogaritur);
    }

    private static byte[] llogarit(String fjalekalimi, byte[] salt, int iteracionet) {
        try {
            PBEKeySpec specifikimi = new PBEKeySpec(fjalekalimi.toCharArray(), salt, iteracionet, BITAT);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(specifikimi).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 nuk është në dispozicion", e);
        }
    }
}
