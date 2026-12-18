package be.quodlibet.boxable.pivot;

/**
 * Raised in strict pagination mode when Boxable breaks a planned page itself.
 * The page after such a break would open without its row group labels; see
 * {@code PivotRenderResult.unplannedPageBreaks()} for the lenient alternative.
 */
public class PivotPaginationException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    public PivotPaginationException(String message) {
        super(message);
    }
}
