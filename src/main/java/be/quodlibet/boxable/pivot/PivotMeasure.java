package be.quodlibet.boxable.pivot;

import be.quodlibet.boxable.HorizontalAlignment;

/**
 * A measure column, repeated beneath every leaf of the column axis.
 */
public final class PivotMeasure {

    /** Wide enough for a formatted currency value at the default 8pt font. */
    public static final float DEFAULT_WIDTH = 55f;

    private final String id;
    private final String label;
    private final Aggregation aggregation;
    private ValueFormatter formatter = Formatters.text();
    private float preferredWidth = DEFAULT_WIDTH;
    private HorizontalAlignment align = HorizontalAlignment.RIGHT;

    private PivotMeasure(String id, String label, Aggregation aggregation) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Pivot measure id must not be empty");
        }
        if (aggregation == null) {
            throw new IllegalArgumentException("Pivot measure '" + id + "' needs an aggregation");
        }
        this.id = id;
        this.label = label == null ? id : label;
        this.aggregation = aggregation;
    }

    public static PivotMeasure of(String id, String label, Aggregation aggregation) {
        return new PivotMeasure(id, label, aggregation);
    }

    public PivotMeasure format(ValueFormatter formatter) {
        this.formatter = formatter == null ? Formatters.text() : formatter;
        return this;
    }

    public PivotMeasure width(float preferredWidth) {
        if (!(preferredWidth > 0f) || Float.isInfinite(preferredWidth)) {
            throw new IllegalArgumentException("Measure '" + id + "' width must be a positive number of points, was "
                    + preferredWidth);
        }
        this.preferredWidth = preferredWidth;
        return this;
    }

    public PivotMeasure align(HorizontalAlignment align) {
        this.align = align == null ? HorizontalAlignment.RIGHT : align;
        return this;
    }

    public String getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public Aggregation getAggregation() {
        return aggregation;
    }

    public ValueFormatter getFormatter() {
        return formatter;
    }

    public float getPreferredWidth() {
        return preferredWidth;
    }

    public HorizontalAlignment getAlign() {
        return align;
    }

    @Override
    public String toString() {
        return label;
    }
}
