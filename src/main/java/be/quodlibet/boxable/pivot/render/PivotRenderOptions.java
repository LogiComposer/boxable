package be.quodlibet.boxable.pivot.render;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.common.PDRectangle;

import be.quodlibet.boxable.FontSet;
import be.quodlibet.boxable.pivot.PivotModel;
import be.quodlibet.boxable.pivot.style.PivotTheme;
import be.quodlibet.boxable.pivot.style.PivotThemes;
import be.quodlibet.boxable.utils.FontUtils;

/**
 * Everything the renderer needs beyond the model itself, with defaults chosen
 * for a wide landscape report.
 */
public final class PivotRenderOptions {

    PivotModel model;
    PivotTheme theme = PivotThemes.businessAnalytics();
    PDRectangle pageSize = PageSize.A2.landscape();
    FontSet fontSet = FontUtils.getDefaultFontSet();
    float margin = 20f;
    float pageTopMargin = 20f;
    float pageBottomMargin = 30f;
    float minColumnWidth = 34f;
    float maxColumnWidth = 160f;
    float minRowHeaderWidth = 60f;
    float rowHeight = 12f;
    float headerRowHeight = 14f;
    String notAvailablePlaceholder = "n/a";
    String totalRowLabel = "Total";
    boolean repeatItemLabels;
    String title;

    /** Vertical gap between a panel and the continuation panel below it. */
    float panelGap = 50f;
    /** A continuation panel starts on a new page rather than leaving fewer than this many data rows before the bottom margin. */
    int minBodyRowsBeforeBreak = 3;
    /** Floor for the font-shrink fallback; below this the original "too wide" error is thrown instead. */
    float minFontSize = 5f;
    /** Sequence of pages when the pivot splits both across and down. */
    PageOrder pageOrder = PageOrder.DOWN_THEN_OVER;
    /** Appended to a row label reprinted at the top of a page because its group continues there. */
    String continuedLabelSuffix = " (cont.)";
    /** Printed in place of the pivot when the model has no records; null prints nothing. */
    String noDataMessage = "No data";
    /** Throw instead of counting when Boxable breaks a planned page itself. */
    boolean strictPagination;
    /** Most leaves either axis may have; guards against a dense axis multiplying out of memory. */
    int maxAxisLeaves = DEFAULT_MAX_AXIS_LEAVES;

    /** Default for {@link #maxAxisLeaves(int)}. */
    public static final int DEFAULT_MAX_AXIS_LEAVES = 1000000;
    final Map<List<String>, Float> columnWidthOverrides = new HashMap<List<String>, Float>();

    public PivotRenderOptions model(PivotModel model) {
        this.model = required(model, "model");
        return this;
    }

    public PivotRenderOptions theme(PivotTheme theme) {
        this.theme = required(theme, "theme");
        return this;
    }

    public PivotRenderOptions pageSize(PDRectangle pageSize) {
        this.pageSize = required(pageSize, "pageSize");
        return this;
    }

    public PivotRenderOptions fontSet(FontSet fontSet) {
        this.fontSet = required(fontSet, "fontSet");
        return this;
    }

    public PivotRenderOptions margin(float margin) {
        this.margin = nonNegative(margin, "margin");
        return this;
    }

    public PivotRenderOptions pageTopMargin(float pageTopMargin) {
        this.pageTopMargin = nonNegative(pageTopMargin, "pageTopMargin");
        return this;
    }

    public PivotRenderOptions pageBottomMargin(float pageBottomMargin) {
        this.pageBottomMargin = nonNegative(pageBottomMargin, "pageBottomMargin");
        return this;
    }

    public PivotRenderOptions minColumnWidth(float minColumnWidth) {
        this.minColumnWidth = nonNegative(minColumnWidth, "minColumnWidth");
        return this;
    }

    public PivotRenderOptions maxColumnWidth(float maxColumnWidth) {
        this.maxColumnWidth = nonNegative(maxColumnWidth, "maxColumnWidth");
        return this;
    }

    public PivotRenderOptions minRowHeaderWidth(float minRowHeaderWidth) {
        this.minRowHeaderWidth = nonNegative(minRowHeaderWidth, "minRowHeaderWidth");
        return this;
    }

    public PivotRenderOptions rowHeight(float rowHeight) {
        this.rowHeight = positive(rowHeight, "rowHeight");
        return this;
    }

    public PivotRenderOptions headerRowHeight(float headerRowHeight) {
        this.headerRowHeight = positive(headerRowHeight, "headerRowHeight");
        return this;
    }

    /** Shown where the payload supplies no value; defaults to {@code n/a}. */
    public PivotRenderOptions notAvailablePlaceholder(String placeholder) {
        this.notAvailablePlaceholder = placeholder;
        return this;
    }

    public PivotRenderOptions totalRowLabel(String totalRowLabel) {
        this.totalRowLabel = totalRowLabel;
        return this;
    }

    /** Prints every row header label instead of merging repeats down the group. */
    public PivotRenderOptions repeatItemLabels(boolean repeatItemLabels) {
        this.repeatItemLabels = repeatItemLabels;
        return this;
    }

    public PivotRenderOptions title(String title) {
        this.title = title;
        return this;
    }

    /** Gap left below a panel before its continuation panel starts on the same page. */
    public PivotRenderOptions panelGap(float panelGap) {
        this.panelGap = nonNegative(panelGap, "panelGap");
        return this;
    }

    /** A continuation panel moves to a new page rather than leaving fewer than this many rows of room. */
    public PivotRenderOptions minBodyRowsBeforeBreak(int minBodyRowsBeforeBreak) {
        this.minBodyRowsBeforeBreak = atLeastOne(minBodyRowsBeforeBreak, "minBodyRowsBeforeBreak");
        return this;
    }

    /** Floor for the automatic font-shrink fallback; below this the pivot reports an error instead. */
    public PivotRenderOptions minFontSize(float minFontSize) {
        this.minFontSize = positive(minFontSize, "minFontSize");
        return this;
    }

    /**
     * Fixes the width of every measure column under one column path, instead
     * of sizing it to its content. The width is not held to
     * {@code [minColumnWidth, maxColumnWidth]}, so it may be narrower than the
     * minimum; values wider than it wrap, and their rows grow taller. Column
     * header labels above it may still widen it, as they widen any column,
     * just enough to fit their words.
     */
    public PivotRenderOptions columnWidth(List<String> columnPath, float width) {
        if (columnPath == null) {
            throw new IllegalArgumentException("columnWidth needs a column path");
        }
        this.columnWidthOverrides.put(Collections.unmodifiableList(new java.util.ArrayList<String>(columnPath)),
                positive(width, "columnWidth for " + columnPath));
        return this;
    }

    private static float nonNegative(float value, String name) {
        if (!(value >= 0f) || Float.isInfinite(value)) {
            throw new IllegalArgumentException(name + " must be zero or more points, was " + value);
        }
        return value;
    }

    private static float positive(float value, String name) {
        if (!(value > 0f) || Float.isInfinite(value)) {
            throw new IllegalArgumentException(name + " must be more than zero points, was " + value);
        }
        return value;
    }

    private static int atLeastOne(int value, String name) {
        if (value < 1) {
            throw new IllegalArgumentException(name + " must be at least 1, was " + value);
        }
        return value;
    }

    private static <T> T required(T value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
        return value;
    }

    /** Sequence of pages when the pivot splits both across and down; defaults to down, then over. */
    public PivotRenderOptions pageOrder(PageOrder pageOrder) {
        this.pageOrder = pageOrder == null ? PageOrder.DOWN_THEN_OVER : pageOrder;
        return this;
    }

    /**
     * Appended to a row group label that is reprinted on the first row of a
     * page because the group continues from the page before; defaults to
     * {@code " (cont.)"}. An empty string reprints the plain label.
     */
    public PivotRenderOptions continuedLabelSuffix(String continuedLabelSuffix) {
        this.continuedLabelSuffix = continuedLabelSuffix == null ? "" : continuedLabelSuffix;
        return this;
    }

    /**
     * Printed, below the title if there is one, when the model has no records
     * at all; defaults to {@code "No data"}. {@code null} draws nothing, so
     * the render adds no pages.
     */
    public PivotRenderOptions noDataMessage(String noDataMessage) {
        this.noDataMessage = noDataMessage;
        return this;
    }

    /**
     * Pages are planned so that Boxable never breaks one itself; when it must
     * (a row taller than a page), the page after opens without its row labels.
     * By default such breaks are counted in
     * {@link PivotRenderResult#unplannedPageBreaks()}; in strict mode the first
     * one throws a {@link be.quodlibet.boxable.pivot.PivotPaginationException}
     * instead.
     */
    public PivotRenderOptions strictPagination(boolean strictPagination) {
        this.strictPagination = strictPagination;
        return this;
    }

    /**
     * The most leaves (body rows, or column groups) either axis may have;
     * beyond it rendering fails at once with a
     * {@link be.quodlibet.boxable.pivot.PivotLimitException} instead of running
     * out of memory. Defaults to {@value #DEFAULT_MAX_AXIS_LEAVES}.
     */
    public PivotRenderOptions maxAxisLeaves(int maxAxisLeaves) {
        if (maxAxisLeaves < 1) {
            throw new IllegalArgumentException("maxAxisLeaves must be at least 1, was " + maxAxisLeaves);
        }
        this.maxAxisLeaves = maxAxisLeaves;
        return this;
    }

    public String getNoDataMessage() {
        return noDataMessage;
    }

    public boolean isStrictPagination() {
        return strictPagination;
    }

    public int getMaxAxisLeaves() {
        return maxAxisLeaves;
    }

    public PageOrder getPageOrder() {
        return pageOrder;
    }

    public String getContinuedLabelSuffix() {
        return continuedLabelSuffix;
    }

    public PivotModel getModel() {
        return model;
    }

    public PDRectangle getPageSize() {
        return pageSize;
    }

    public float getMargin() {
        return margin;
    }

    public float printableWidth() {
        return pageSize.getWidth() - 2f * margin;
    }

    public float getPanelGap() {
        return panelGap;
    }

    public int getMinBodyRowsBeforeBreak() {
        return minBodyRowsBeforeBreak;
    }

    public float getMinFontSize() {
        return minFontSize;
    }

    public Map<List<String>, Float> getColumnWidthOverrides() {
        return Collections.unmodifiableMap(columnWidthOverrides);
    }
}
