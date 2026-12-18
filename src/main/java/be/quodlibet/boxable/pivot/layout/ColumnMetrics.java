package be.quodlibet.boxable.pivot.layout;

import be.quodlibet.boxable.pivot.PivotMeasure;

/** Text measurements for the column layout. */
public interface ColumnMetrics {

    /** Width that fits the measure's widest formatted value under this leaf. */
    float leafWidth(AxisNode columnLeaf, PivotMeasure measure);

    /** Width of the label on one line. */
    float headerLabelWidth(String label, int level);

    /** Width of the label's widest word. */
    float headerMinWidth(String label, int level);

    /** Widest a column may grow to fit a header label. */
    float maxColumnWidth();
}
