package fshmn.kerkesat.common.modeli;

import java.io.Serializable;

/** Emri dhe bajtat e një dokumenti, kur ai kalon nëpër rrjet (ngarkim ose shkarkim). */
public record DokumentMePermbajtje(String emri, byte[] permbajtja) implements Serializable {
}
