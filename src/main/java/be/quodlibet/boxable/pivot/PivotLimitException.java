package be.quodlibet.boxable.pivot;

/**
 * The pivot would exceed a configured size limit, for example a dense axis
 * whose combinations multiply into millions of rows. Raised before the work is
 * done, rather than running out of memory part way through it.
 */
public class PivotLimitException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    public PivotLimitException(String message) {
        super(message);
    }
}
