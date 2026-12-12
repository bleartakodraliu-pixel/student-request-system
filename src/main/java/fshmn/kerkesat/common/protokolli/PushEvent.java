package fshmn.kerkesat.common.protokolli;

import java.io.Serializable;

/** Mesazh që serveri e dërgon me iniciativën e vet, pa e kërkuar klienti (statusi në kohë reale). */
public record PushEvent(Lloji lloji, Serializable teDhenat) implements Serializable {

    public enum Lloji {
        /** Mesazhi i parë pas lidhjes; klienti nuk dërgon asgjë para se ta marrë. */
        MIRESEVINI,
        /** Serveri e ka arritur numrin maksimal të klientëve dhe po e mbyll lidhjen. */
        SERVERI_I_ZENE,
        /** teDhenat: KerkesaPermbledhje me gjendjen e re */
        KERKESA_NDRYSHOI,
        /** teDhenat: Njoftimi */
        NJOFTIM_I_RI
    }
}
