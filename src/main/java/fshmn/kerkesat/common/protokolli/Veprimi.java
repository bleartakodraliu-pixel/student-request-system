package fshmn.kerkesat.common.protokolli;

/** Veprimet që klienti mund t'i kërkojë nga serveri. Në koment: tipi i të dhënave që dërgohen. */
public enum Veprimi {
    HYR,                      // Ngarkesat.Kredencialet
    PING,                     // null
    LISTO_KERKESAT,           // null
    MERR_DETAJET,             // Long (id e kërkesës)
    PARAQIT_KERKESE,          // Ngarkesat.KerkeseERe
    MERR_NE_SHQYRTIM,         // Ngarkesat.NdryshimStatusi
    KERKO_PLOTESIM,           // Ngarkesat.NdryshimStatusi
    PLOTESO_KERKESEN,         // Ngarkesat.Plotesimi
    DERGO_TE_PERGJEGJESI,     // Ngarkesat.NdryshimStatusi
    APROVO,                   // Ngarkesat.NdryshimStatusi
    REFUZO,                   // Ngarkesat.NdryshimStatusi
    DERGO_MESAZH,             // Ngarkesat.MesazhIRi
    SHKARKO_DOKUMENT,         // Long (id e dokumentit)
    LISTO_NJOFTIMET,          // null
    SHENO_NJOFTIMET_LEXUAR    // Long (id e njoftimit të fundit që e pa përdoruesi)
}
