package fshmn.kerkesat.common.modeli;

import java.io.Serializable;

/** Të dhënat publike të përdoruesit. Hash-i i fjalëkalimit nuk del kurrë nga serveri. */
public record PerdoruesiInfo(long id, String username, String emriPlote, Roli roli) implements Serializable {
}
