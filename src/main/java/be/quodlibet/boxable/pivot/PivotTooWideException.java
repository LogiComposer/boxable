package be.quodlibet.boxable.pivot;

/**
 * The pivot, or one of its columns, cannot fit the printable width even when
 * split into panels. The renderer retries at a smaller font on this exception
 * only, so an unrelated {@link IllegalStateException} (from a formatter or a
 * comparator, say) is never mistaken for "too wide" and retried.
 */
public class PivotTooWideException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    public PivotTooWideException(String message) {
        super(message);
    }
}
