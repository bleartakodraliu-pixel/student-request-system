package fshmn.kerkesat.client.rrjeti;

import fshmn.kerkesat.common.protokolli.PushEvent;

/** Thirret nga thread-i i rrjetit; GUI-ja duhet të kalojë vetë në Event Dispatch Thread. */
public interface DegjuesiLidhjes {

    void ngjarje(PushEvent ngjarja);

    /** Lidhja u këput; klienti po provon të rilidhet. */
    void uShkeput();

    /** Lidhja u rikthye; të dhënat në ekran duhen rifreskuar. */
    void uRilidh();
}
