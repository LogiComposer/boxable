package be.quodlibet.boxable.pivot.render;

import java.util.List;

import be.quodlibet.boxable.pivot.layout.PanelSplitter;
import be.quodlibet.boxable.pivot.layout.RowPaginator;

/** Plans which rows go on which page. */
final class PagePlanner {

    private final RenderSettings settings;
    private final CellWriter writer;

    PagePlanner(CellWriter writer) {
        this.settings = writer.settings();
        this.writer = writer;
    }

    /** Plans row blocks for panels sharing rows; previousEndY NaN means a fresh page. */
    PagePlan plan(List<PanelSplitter.Panel> panels, PanelMetrics m, float previousEndY) {
        int dataRows = m.dataRows;
        RowPaginator.Plan plan = null;
        for (boolean withRowRange : new boolean[] { false, true }) {
            float caption = 0f;
            for (PanelSplitter.Panel panel : panels) {
                caption = Math.max(caption, m.captionHeight(writer.caption(panel,
                        withRowRange ? new RowPaginator.Block(dataRows - 1, dataRows) : null, dataRows)));
            }
            float header = caption + m.headerLevelsHeight;
            float fullSpace = settings.topOfPage() - settings.pageBottomMargin - header;
            float firstSpace;
            int minRows;
            if (Float.isNaN(previousEndY)) {
                firstSpace = fullSpace;
                minRows = 1;
            } else {
                float remaining = previousEndY - settings.panelGap - settings.pageBottomMargin;
                firstSpace = clearsBoxableHeaderCheck(remaining, header, m) ? remaining - header : 0f;
                minRows = settings.minBodyRowsBeforeBreak;
            }
            plan = RowPaginator.plan(m.heights, m.firstHeights, m.lastIsTotal(), firstSpace, fullSpace, minRows,
                    settings.rowHeight);
            if (!withRowRange && plan.getBlocks().size() == 1) {
                return new PagePlan(plan, false, dataRows);
            }
        }
        return new PagePlan(plan, true, dataRows);
    }

    /** Boxable breaks between header rows unless 2 * header - lastHeaderRow + firstBodyRow fits. */
    private boolean clearsBoxableHeaderCheck(float remaining, float header, PanelMetrics m) {
        float firstBody = m.firstHeights.length == 0 ? settings.rowHeight : m.firstHeights[0];
        return remaining > 2f * header - m.lastHeaderRowHeight + firstBody;
    }

    /** A panel's row plan and its captions. */
    final class PagePlan {

        final RowPaginator.Plan rows;
        private final boolean showsRowRange;
        private final int dataRows;

        PagePlan(RowPaginator.Plan rows, boolean showsRowRange, int dataRows) {
            this.rows = rows;
            this.showsRowRange = showsRowRange;
            this.dataRows = dataRows;
        }

        String captionFor(PanelSplitter.Panel panel, RowPaginator.Block block) {
            return writer.caption(panel, showsRowRange ? block : null, dataRows);
        }
    }
}
