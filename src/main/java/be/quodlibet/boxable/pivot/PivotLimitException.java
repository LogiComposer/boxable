package be.quodlibet.boxable.pivot;

/** Thrown when a pivot would exceed a configured size limit. */
public class PivotLimitException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    public PivotLimitException(String message) {
        super(message);
    }
}
