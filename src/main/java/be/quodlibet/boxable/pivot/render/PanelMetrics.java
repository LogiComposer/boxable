package be.quodlibet.boxable.pivot.render;

import java.util.List;

/** Measured heights for one panel, or the tallest across several. Holds no Boxable rows. */
final class PanelMetrics {

    private final RowMeasurer measurer;
    private final float tableWidth;
    final float headerLevelsHeight;
    final float lastHeaderRowHeight;
    final float[] heights;
    final float[] firstHeights;
    final int dataRows;
    private final List<PanelMetrics> parts;

    PanelMetrics(RowMeasurer measurer, float tableWidth, float headerLevelsHeight, float lastHeaderRowHeight,
            float[] heights, float[] firstHeights, int dataRows, List<PanelMetrics> parts) {
        this.measurer = measurer;
        this.tableWidth = tableWidth;
        this.headerLevelsHeight = headerLevelsHeight;
        this.lastHeaderRowHeight = lastHeaderRowHeight;
        this.heights = heights;
        this.firstHeights = firstHeights;
        this.dataRows = dataRows;
        this.parts = parts;
    }

    /** Row by row, the tallest of several panels: for panels that share their page breaks. */
    static PanelMetrics tallest(List<PanelMetrics> all) {
        PanelMetrics first = all.get(0);
        float[] heights = first.heights.clone();
        float[] firstHeights = first.firstHeights.clone();
        float levels = 0f;
        float last = 0f;
        for (PanelMetrics m : all) {
            levels = Math.max(levels, m.headerLevelsHeight);
            last = Math.max(last, m.lastHeaderRowHeight);
            for (int i = 0; i < heights.length; i++) {
                heights[i] = Math.max(heights[i], m.heights[i]);
                firstHeights[i] = Math.max(firstHeights[i], m.firstHeights[i]);
            }
        }
        return new PanelMetrics(first.measurer, 0f, levels, last, heights, firstHeights, first.dataRows, all);
    }

    /** True when the body ends with the total row. */
    boolean lastIsTotal() {
        return heights.length > dataRows;
    }

    /** Height of a caption row holding this text, at this panel's width (the widest part's, when several). */
    float captionHeight(String caption) {
        if (caption.isEmpty()) {
            return 0f;
        }
        if (parts != null) {
            float tallest = 0f;
            for (PanelMetrics part : parts) {
                tallest = Math.max(tallest, part.captionHeight(caption));
            }
            return tallest;
        }
        return measurer.captionHeight(caption, tableWidth);
    }
}
