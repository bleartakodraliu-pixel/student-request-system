package fshmn.kerkesat.common.protokolli;

/**
 * Korniza u lexua e plotë, por përmbajtja nuk është mesazh i vlefshëm.
 * Rrjedha mbetet e sinkronizuar, prandaj lidhja mund të vazhdojë.
 */
public class MesazhIPavlefshemException extends Exception {
    private static final long serialVersionUID = 1L;

    public MesazhIPavlefshemException(String mesazhi, Throwable shkaku) {
        super(mesazhi, shkaku);
    }
}
