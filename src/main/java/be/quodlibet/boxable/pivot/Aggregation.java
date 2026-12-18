package be.quodlibet.boxable.pivot;

/**
 * Aggregation applied to a measure by the reporting back end.
 * <p>
 * In the source payload a metric is an object with a single key naming its
 * aggregation, for example <code>{"sum": 4000}</code>.
 */
public enum Aggregation {

    SUM("sum"),
    COUNT("count"),
    CALC("calc"),
    AVG("avg"),
    MIN("min"),
    MAX("max");

    private final String jsonKey;

    Aggregation(String jsonKey) {
        this.jsonKey = jsonKey;
    }

    public String getJsonKey() {
        return jsonKey;
    }

    public static Aggregation fromJsonKey(String key) {
        for (Aggregation aggregation : values()) {
            if (aggregation.jsonKey.equals(key)) {
                return aggregation;
            }
        }
        throw new IllegalArgumentException("Unknown aggregation key '" + key + "'");
    }
}
