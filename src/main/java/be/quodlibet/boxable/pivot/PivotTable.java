package be.quodlibet.boxable.pivot;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;

import be.quodlibet.boxable.FontSet;
import be.quodlibet.boxable.pivot.render.PageOrder;
import be.quodlibet.boxable.pivot.render.PageSize;
import be.quodlibet.boxable.pivot.render.PivotRenderOptions;
import be.quodlibet.boxable.pivot.render.PivotRenderResult;
import be.quodlibet.boxable.pivot.render.PivotTableRenderer;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.pivot.style.PivotTheme;
import be.quodlibet.boxable.pivot.style.RowGroupRule;
import be.quodlibet.boxable.pivot.style.RowGroupScope;

/**
 * Renders a crosstab as one or more report tables.
 * <p>
 * Despite the name this is <em>not</em> a subclass of
 * {@link be.quodlibet.boxable.Table}. Boxable's drawing pipeline is private
 * below {@code draw()}, so a pivot composes ordinary rows and cells onto plain
 * {@link be.quodlibet.boxable.BaseTable} instances instead of overriding it.
 * When the pivot is wider than the page it is emitted as several tables, each
 * repeating the row header columns.
 *
 * <pre>
 * PivotTable.builder()
 *         .model(model)
 *         .pageSize(PageSize.A2, Orientation.LANDSCAPE)
 *         .theme(PivotThemes.businessAnalytics())
 *         .ppeRule("_75bb24a1_0", PivotStyle.create().fillColor(highlight))
 *         .build()
 *         .renderTo(document);
 * </pre>
 */
public final class PivotTable {

    private final PivotRenderOptions options;
    private final PageSize[] autoCandidates;
    private final PageSize.Orientation autoOrientation;

    private PivotTable(PivotRenderOptions options, PageSize[] autoCandidates,
            PageSize.Orientation autoOrientation) {
        this.options = options;
        this.autoCandidates = autoCandidates;
        this.autoOrientation = autoOrientation;
    }

    public static Builder builder() {
        return new Builder();
    }

    public PivotRenderResult renderTo(PDDocument document) throws IOException {
        if (autoCandidates != null) {
            float required = new PivotTableRenderer(options).measureUnsplitWidth();
            PageSize chosen = PageSize.smallestFitting(required, autoOrientation, options.getMargin(),
                    autoCandidates);
            options.pageSize(chosen.of(autoOrientation));
        }
        return new PivotTableRenderer(options).render(document);
    }

    /** The options this pivot will render with, after any automatic page sizing. */
    public PivotRenderOptions getOptions() {
        return options;
    }

    public static final class Builder {

        private final PivotRenderOptions options = new PivotRenderOptions();
        private final Map<String, PivotStyle> ppeRules = new LinkedHashMap<String, PivotStyle>();
        private final List<RowGroupRule> rowGroupRules = new ArrayList<RowGroupRule>();
        private PivotTheme theme;
        private PageSize[] autoCandidates;
        private PageSize.Orientation autoOrientation = PageSize.Orientation.LANDSCAPE;

        public Builder model(PivotModel model) {
            options.model(model);
            return this;
        }

        public Builder theme(PivotTheme theme) {
            this.theme = theme;
            return this;
        }

        public Builder pageSize(PDRectangle pageSize) {
            options.pageSize(pageSize);
            this.autoCandidates = null;
            return this;
        }

        public Builder pageSize(PageSize pageSize, PageSize.Orientation orientation) {
            return pageSize(pageSize.of(orientation));
        }

        /**
         * Picks the smallest of the given sizes that renders the pivot as a single
         * table, falling back to the largest and splitting when none of them can.
         */
        public Builder autoPageSize(PageSize.Orientation orientation, PageSize... candidates) {
            this.autoCandidates = candidates.clone();
            this.autoOrientation = orientation;
            return this;
        }

        public Builder fontSet(FontSet fontSet) {
            options.fontSet(fontSet);
            return this;
        }

        public Builder margin(float margin) {
            options.margin(margin);
            return this;
        }

        public Builder title(String title) {
            options.title(title);
            return this;
        }

        public Builder notAvailablePlaceholder(String placeholder) {
            options.notAvailablePlaceholder(placeholder);
            return this;
        }

        public Builder totalRowLabel(String totalRowLabel) {
            options.totalRowLabel(totalRowLabel);
            return this;
        }

        public Builder repeatItemLabels(boolean repeatItemLabels) {
            options.repeatItemLabels(repeatItemLabels);
            return this;
        }

        public Builder rowHeight(float rowHeight) {
            options.rowHeight(rowHeight);
            return this;
        }

        public Builder columnWidthRange(float minimum, float maximum) {
            options.minColumnWidth(minimum);
            options.maxColumnWidth(maximum);
            return this;
        }

        /** Fixes one column's width instead of letting it size to its content. */
        public Builder columnWidth(List<String> columnPath, float width) {
            options.columnWidth(columnPath, width);
            return this;
        }

        /**
         * The order pages print in when the pivot splits both across into
         * panels and down into pages; {@link PageOrder#DOWN_THEN_OVER} by default.
         */
        public Builder pageOrder(PageOrder pageOrder) {
            options.pageOrder(pageOrder);
            return this;
        }

        /**
         * Suffix for a row group label reprinted at the top of a page because
         * the group continues there; {@code " (cont.)"} by default, empty for
         * the plain label.
         */
        public Builder continuedLabelSuffix(String suffix) {
            options.continuedLabelSuffix(suffix);
            return this;
        }

        /** Gap left below a panel before its continuation panel starts on the same page. */
        public Builder panelGap(float panelGap) {
            options.panelGap(panelGap);
            return this;
        }

        /** A continuation panel moves to a new page rather than leaving fewer than this many rows of room. */
        public Builder minBodyRowsBeforeBreak(int minBodyRowsBeforeBreak) {
            options.minBodyRowsBeforeBreak(minBodyRowsBeforeBreak);
            return this;
        }

        /** Floor for the automatic font-shrink fallback used when a column cannot otherwise fit. */
        public Builder minFontSize(float minFontSize) {
            options.minFontSize(minFontSize);
            return this;
        }

        /**
         * Styles the cells of any intersection whose {@code ppe} flag of this name
         * is explicitly true. Order of declaration is the order rules are layered.
         */
        public Builder ppeRule(String ruleId, PivotStyle style) {
            ppeRules.put(ruleId, style);
            return this;
        }

        /**
         * Colors a row group of the given row field (for example
         * {@code "region"}) when any record inside it has the named {@code ppe}
         * flag explicitly true. The scope says whether only the group's label
         * column is colored, or the whole band of its rows. Rules layer in
         * declaration order, after any the theme already has.
         */
        public Builder rowGroupRule(String fieldId, String ppeRuleId, PivotStyle style, RowGroupScope scope) {
            rowGroupRules.add(new RowGroupRule(fieldId, ppeRuleId, style, scope));
            return this;
        }

        /** Printed in place of the pivot when the model has no records; {@code null} prints nothing. */
        public Builder noDataMessage(String message) {
            options.noDataMessage(message);
            return this;
        }

        /** Throw on any page break Boxable makes itself, instead of only counting it. */
        public Builder strictPagination(boolean strict) {
            options.strictPagination(strict);
            return this;
        }

        /** The most leaves either axis may have before rendering refuses; see {@link PivotRenderOptions#maxAxisLeaves(int)}. */
        public Builder maxAxisLeaves(int maxAxisLeaves) {
            options.maxAxisLeaves(maxAxisLeaves);
            return this;
        }

        public PivotTable build() {
            if (options.getModel() == null) {
                throw new IllegalStateException("A pivot needs a model");
            }
            // A copy, so the rules added below never leak into a theme the caller shares.
            PivotTheme resolved = theme == null ? PivotTheme.create() : theme.copy();
            for (Map.Entry<String, PivotStyle> rule : ppeRules.entrySet()) {
                resolved.ppeRule(rule.getKey(), rule.getValue());
            }
            for (RowGroupRule rule : rowGroupRules) {
                resolved.rowGroupRule(rule.getFieldId(), rule.getPpeRuleId(), rule.getStyle(), rule.getScope());
            }
            options.theme(resolved);
            return new PivotTable(options, autoCandidates, autoOrientation);
        }
    }
}
