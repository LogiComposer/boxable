package be.quodlibet.boxable.pivot;

/** Thrown in strict mode when Boxable breaks a planned page itself. */
public class PivotPaginationException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    public PivotPaginationException(String message) {
        super(message);
    }
}
