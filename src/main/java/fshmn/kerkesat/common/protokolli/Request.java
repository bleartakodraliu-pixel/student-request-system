package fshmn.kerkesat.common.protokolli;

import java.io.Serializable;

/**
 * Mesazh nga klienti te serveri.
 *
 * @param nr numër që e zgjedh klienti; serveri e kthen të njëjtin në {@link Response},
 *           që klienti ta dijë cilës kërkesë i takon përgjigjja
 */
public record Request(long nr, Veprimi veprimi, Serializable teDhenat) implements Serializable {
}
