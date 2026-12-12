package fshmn.kerkesat.common.protokolli;

/** Rezultati i një kërkese të protokollit (i ngjashëm me kodet e statusit në HTTP). */
public enum KodiPergjigjes {
    OK,
    /** Të dhëna të pavlefshme ose mesazh i pakuptueshëm. */
    E_PAVLEFSHME,
    /** Përdoruesi nuk është kyçur, ose kredencialet janë të gabuara. */
    JO_I_KYCUR,
    /** Përdoruesi është kyçur, por nuk e ka këtë të drejtë. */
    E_PAAUTORIZUAR,
    NUK_U_GJET,
    /** Dikush tjetër e ka ndryshuar kërkesën ndërkohë. */
    KONFLIKT,
    GABIM_SERVERI
}
