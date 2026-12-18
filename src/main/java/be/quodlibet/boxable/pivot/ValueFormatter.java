package be.quodlibet.boxable.pivot;

/** Formats a measure value as text. Implementations must be thread safe. */
public interface ValueFormatter {

    String format(Object value);
}
