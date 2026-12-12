package fshmn.kerkesat.server.logjika;

import static fshmn.kerkesat.common.modeli.Statusi.APROVUAR;
import static fshmn.kerkesat.common.modeli.Statusi.KERKON_PLOTESIM;
import static fshmn.kerkesat.common.modeli.Statusi.NE_SHQYRTIM;
import static fshmn.kerkesat.common.modeli.Statusi.PARAQITUR;
import static fshmn.kerkesat.common.modeli.Statusi.REFUZUAR;
import static fshmn.kerkesat.common.modeli.Statusi.TE_PERGJEGJESI;

import fshmn.kerkesat.common.modeli.Statusi;

/** Kalimet e lejuara të statusit. Çdo kalim që nuk është këtu, nuk ekziston. */
enum Kalimi {
    MERR_NE_SHQYRTIM(PARAQITUR, NE_SHQYRTIM),
    KERKO_PLOTESIM(NE_SHQYRTIM, KERKON_PLOTESIM),
    PLOTESO(KERKON_PLOTESIM, NE_SHQYRTIM),
    DERGO_TE_PERGJEGJESI(NE_SHQYRTIM, TE_PERGJEGJESI),
    APROVO(TE_PERGJEGJESI, APROVUAR),
    REFUZO(TE_PERGJEGJESI, REFUZUAR);

    final Statusi nga;
    final Statusi ne;

    Kalimi(Statusi nga, Statusi ne) {
        this.nga = nga;
        this.ne = ne;
    }
}
