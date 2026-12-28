package be.quodlibet.boxable.pivot;

/** Thrown when the pivot cannot fit the page width; the renderer retries only on this. */
public class PivotTooWideException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    public PivotTooWideException(String message) {
        super(message);
    }
}
