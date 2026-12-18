package be.quodlibet.boxable.pivot.render;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.common.PDRectangle;

import be.quodlibet.boxable.FontSet;
import be.quodlibet.boxable.pivot.PivotModel;
import be.quodlibet.boxable.pivot.style.PivotTheme;

/**
 * An immutable, validated copy of {@link PivotRenderOptions}, taken when a
 * renderer is created. Changing the options, or the theme they hold,
 * afterwards does not affect a renderer already made from them.
 */
final class RenderSettings {

    final PivotModel model;
    final PivotTheme theme;
    final PDRectangle pageSize;
    final FontSet fontSet;
    final float margin;
    final float pageTopMargin;
    final float pageBottomMargin;
    final float minColumnWidth;
    final float maxColumnWidth;
    final float minRowHeaderWidth;
    final float rowHeight;
    final float headerRowHeight;
    final String notAvailablePlaceholder;
    final String totalRowLabel;
    final boolean repeatItemLabels;
    final String title;
    final float panelGap;
    final int minBodyRowsBeforeBreak;
    final float minFontSize;
    final Map<List<String>, Float> columnWidthOverrides;
    final PageOrder pageOrder;
    final String continuedLabelSuffix;
    final String noDataMessage;
    final boolean strictPagination;
    final int maxAxisLeaves;

    RenderSettings(PivotRenderOptions options) {
        if (options == null) {
            throw new IllegalArgumentException("A pivot renderer needs options");
        }
        if (options.model == null) {
            throw new IllegalArgumentException("A pivot renderer needs a model");
        }
        this.model = options.model;
        this.theme = options.theme.copy();
        PDRectangle page = options.pageSize;
        this.pageSize = new PDRectangle(page.getLowerLeftX(), page.getLowerLeftY(), page.getWidth(),
                page.getHeight());
        this.fontSet = options.fontSet;
        this.margin = options.margin;
        this.pageTopMargin = options.pageTopMargin;
        this.pageBottomMargin = options.pageBottomMargin;
        this.minColumnWidth = options.minColumnWidth;
        this.maxColumnWidth = options.maxColumnWidth;
        this.minRowHeaderWidth = options.minRowHeaderWidth;
        this.rowHeight = options.rowHeight;
        this.headerRowHeight = options.headerRowHeight;
        this.notAvailablePlaceholder = options.notAvailablePlaceholder == null ? ""
                : options.notAvailablePlaceholder;
        this.totalRowLabel = options.totalRowLabel;
        this.repeatItemLabels = options.repeatItemLabels;
        this.title = options.title;
        this.panelGap = options.panelGap;
        this.minBodyRowsBeforeBreak = options.minBodyRowsBeforeBreak;
        this.minFontSize = options.minFontSize;
        this.columnWidthOverrides = Collections
                .unmodifiableMap(new HashMap<List<String>, Float>(options.columnWidthOverrides));
        this.pageOrder = options.pageOrder;
        this.continuedLabelSuffix = options.continuedLabelSuffix;
        this.noDataMessage = options.noDataMessage;
        this.strictPagination = options.strictPagination;
        this.maxAxisLeaves = options.maxAxisLeaves;

        if (minColumnWidth > maxColumnWidth) {
            throw new IllegalArgumentException("minColumnWidth (" + minColumnWidth
                    + ") must not exceed maxColumnWidth (" + maxColumnWidth + ")");
        }
        if (printableWidth() <= 0f) {
            throw new IllegalArgumentException("Margins of " + margin + "pt leave no width on a "
                    + pageSize.getWidth() + "pt wide page");
        }
        if (topOfPage() - pageBottomMargin <= headerRowHeight + rowHeight) {
            throw new IllegalArgumentException("A " + pageSize.getHeight() + "pt tall page with a " + margin
                    + "pt margin and a " + pageBottomMargin + "pt bottom margin has no room for even one row");
        }
    }

    float printableWidth() {
        return pageSize.getWidth() - 2f * margin;
    }

    /** Where a table starts on a fresh page. */
    float topOfPage() {
        return pageSize.getHeight() - margin;
    }
}
