package be.quodlibet.boxable.pivot.render;

import be.quodlibet.boxable.pivot.layout.PivotLayout;

/**
 * What a render produced: how the pivot was split, how much paper it took, and
 * where the cursor ended up so another block can follow it.
 */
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

    /**
     * Page breaks Boxable had to make inside a planned page; 0 in normal use.
     * Each one starts a page whose first row has no row group labels, so a
     * non-zero value means a row is taller than a page, or row measuring
     * disagreed with drawing.
     */
    public int unplannedPageBreaks() {
        return unplannedPageBreaks;
    }

    /** Number of report tables the pivot was split into; 1 when it fitted. */
    public int panelCount() {
        return layout.getPanelCount();
    }

    /** Pages added to the document by this render. */
    public int pageCount() {
        return pageCount;
    }

    /** The y position below the last table drawn. */
    public float endY() {
        return endY;
    }

    /** Width the pivot would need as a single unsplit table. */
    public float unsplitWidth() {
        return layout.getUnsplitWidth();
    }

    public PivotLayout layout() {
        return layout;
    }

    /**
     * The uniform font-size multiplier applied to fit the pivot; 1 unless the
     * shrink-to-fit fallback had to reduce it because a column could not fit
     * at full size on any panel.
     */
    public float fontScale() {
        return fontScale;
    }

    @Override
    public String toString() {
        return "pivot rendered in " + panelCount() + " panel(s) across " + pageCount + " page(s)";
    }
}
