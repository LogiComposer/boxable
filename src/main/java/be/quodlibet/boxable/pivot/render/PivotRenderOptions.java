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

/** Render settings for a pivot, with defaults for a wide landscape report. */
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

    float panelGap = 50f;
    int minBodyRowsBeforeBreak = 3;
    float minFontSize = 5f;
    PageOrder pageOrder = PageOrder.DOWN_THEN_OVER;
    String continuedLabelSuffix = " (cont.)";
    String noDataMessage = "No data";
    boolean strictPagination;
    int maxAxisLeaves = DEFAULT_MAX_AXIS_LEAVES;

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

    /** Shown where a value is missing. */
    public PivotRenderOptions notAvailablePlaceholder(String placeholder) {
        this.notAvailablePlaceholder = placeholder;
        return this;
    }

    public PivotRenderOptions totalRowLabel(String totalRowLabel) {
        this.totalRowLabel = totalRowLabel;
        return this;
    }

    /** Prints every row label instead of merging repeats. */
    public PivotRenderOptions repeatItemLabels(boolean repeatItemLabels) {
        this.repeatItemLabels = repeatItemLabels;
        return this;
    }

    public PivotRenderOptions title(String title) {
        this.title = title;
        return this;
    }

    /** Gap between a panel and the next panel on the same page. */
    public PivotRenderOptions panelGap(float panelGap) {
        this.panelGap = nonNegative(panelGap, "panelGap");
        return this;
    }

    /** A panel starts a new page if fewer rows than this would fit. */
    public PivotRenderOptions minBodyRowsBeforeBreak(int minBodyRowsBeforeBreak) {
        this.minBodyRowsBeforeBreak = atLeastOne(minBodyRowsBeforeBreak, "minBodyRowsBeforeBreak");
        return this;
    }

    /** Smallest font the shrink fallback may use before failing. */
    public PivotRenderOptions minFontSize(float minFontSize) {
        this.minFontSize = positive(minFontSize, "minFontSize");
        return this;
    }

    /** Fixes the width of the measure columns under one column path; min and max widths do not apply. */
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

    /** Page order when the pivot splits both across and down. */
    public PivotRenderOptions pageOrder(PageOrder pageOrder) {
        this.pageOrder = pageOrder == null ? PageOrder.DOWN_THEN_OVER : pageOrder;
        return this;
    }

    /** Added to a row label repeated at the top of a page; null means no suffix. */
    public PivotRenderOptions continuedLabelSuffix(String continuedLabelSuffix) {
        this.continuedLabelSuffix = continuedLabelSuffix == null ? "" : continuedLabelSuffix;
        return this;
    }

    /** Printed when the model has no records; null draws nothing. */
    public PivotRenderOptions noDataMessage(String noDataMessage) {
        this.noDataMessage = noDataMessage;
        return this;
    }

    /** Throws PivotPaginationException on an unplanned page break instead of counting it. */
    public PivotRenderOptions strictPagination(boolean strictPagination) {
        this.strictPagination = strictPagination;
        return this;
    }

    /** Most leaves either axis may have; more throws PivotLimitException. */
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
