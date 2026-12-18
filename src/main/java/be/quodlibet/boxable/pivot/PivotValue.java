package be.quodlibet.boxable.pivot;

/** One measure value at a row/column intersection; missing values show a placeholder. */
public final class PivotValue {

    private static final PivotValue NOT_AVAILABLE = new PivotValue(null, null, true);

    private final Object value;
    private final Aggregation aggregation;
    private final boolean notAvailable;

    private PivotValue(Object value, Aggregation aggregation, boolean notAvailable) {
        this.value = value;
        this.aggregation = aggregation;
        this.notAvailable = notAvailable;
    }

    public static PivotValue of(Object value, Aggregation aggregation) {
        if (value == null) {
            return NOT_AVAILABLE;
        }
        return new PivotValue(value, aggregation, false);
    }

    public static PivotValue notAvailable() {
        return NOT_AVAILABLE;
    }

    public Object getValue() {
        return value;
    }

    public Aggregation getAggregation() {
        return aggregation;
    }

    public boolean isNotAvailable() {
        return notAvailable;
    }

    public String format(ValueFormatter formatter, String notAvailablePlaceholder) {
        return notAvailable ? notAvailablePlaceholder : formatter.format(value);
    }

    @Override
    public String toString() {
        return notAvailable ? "n/a" : String.valueOf(value);
    }
}
