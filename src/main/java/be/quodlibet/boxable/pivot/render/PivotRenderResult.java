package be.quodlibet.boxable.pivot.render;

import be.quodlibet.boxable.pivot.layout.PivotLayout;

/** The outcome of one render. */
public final class PivotRenderResult {

    private final PivotLayout layout;
    private final int pageCount;
    private final float endY;
    private final float fontScale;
    private final int unplannedPageBreaks;

    PivotRenderResult(PivotLayout layout, int pageCount, float endY, float fontScale, int unplannedPageBreaks) {
        this.layout = layout;
        this.pageCount = pageCount;
        this.endY = endY;
        this.fontScale = fontScale;
        this.unplannedPageBreaks = unplannedPageBreaks;
    }

    /** Page breaks Boxable made itself; 0 in normal use. */
    public int unplannedPageBreaks() {
        return unplannedPageBreaks;
    }

    /** Number of tables the pivot was split into. */
    public int panelCount() {
        return layout.getPanelCount();
    }

    /** Pages added to the document by this render. */
    public int pageCount() {
        return pageCount;
    }

    /** Y position below the last table drawn. */
    public float endY() {
        return endY;
    }

    public float unsplitWidth() {
        return layout.getUnsplitWidth();
    }

    public PivotLayout layout() {
        return layout;
    }

    /** Font size multiplier; below 1 when the font was shrunk to fit. */
    public float fontScale() {
        return fontScale;
    }

    @Override
    public String toString() {
        return "pivot rendered in " + panelCount() + " panel(s) across " + pageCount + " page(s)";
    }
}
