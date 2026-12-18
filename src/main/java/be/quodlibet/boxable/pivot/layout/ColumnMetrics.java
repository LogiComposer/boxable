package be.quodlibet.boxable.pivot.layout;

import be.quodlibet.boxable.pivot.PivotMeasure;

/**
 * Supplies the text measurements the column layout needs.
 * <p>
 * Keeping this an interface is what lets the layout stay free of PDFBox: the
 * render layer implements it against a real font, and tests supply a stub.
 */
public interface ColumnMetrics {

    /**
     * Preferred width for the cells of one measure beneath one column leaf,
     * wide enough for the measure's widest formatted value.
     */
    float leafWidth(AxisNode columnLeaf, PivotMeasure measure);

    /** Width needed to render a header label on a single line at the given level. */
    float headerLabelWidth(String label, int level);

    /**
     * Width needed to render the label's widest word at the given level; the
     * least a header can be widened to and still let the cell wrap the rest,
     * rather than growing without limit to fit a long label on one line.
     */
    float headerMinWidth(String label, int level);

    /** The widest a column may grow to accommodate a header label. */
    float maxColumnWidth();
}
