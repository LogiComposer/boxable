package be.quodlibet.boxable.pivot;

/**
 * Renders a measure value as display text. Implementations must be thread safe.
 */
public interface ValueFormatter {

    String format(Object value);
}
