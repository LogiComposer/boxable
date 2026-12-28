package be.quodlibet.boxable.pivot.render;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;

import be.quodlibet.boxable.BaseTable;
import be.quodlibet.boxable.page.DefaultPageProvider;
import be.quodlibet.boxable.pivot.PivotPaginationException;
import be.quodlibet.boxable.pivot.layout.PanelSplitter;
import be.quodlibet.boxable.pivot.layout.RowPaginator;

/** Draws a pivot model as PDF tables. Not thread safe: Boxable's FontUtils caches are shared. */
public final class PivotTableRenderer {

    private final RenderSettings settings;
    private final PivotSizer sizer;
    private final RowGroupStyler groups;

    /** @throws IllegalArgumentException if the options are inconsistent */
    public PivotTableRenderer(PivotRenderOptions options) {
        this.settings = new RenderSettings(options);
        this.sizer = new PivotSizer(settings);
        this.groups = new RowGroupStyler(settings.model, settings.theme);
    }

    /** Width the pivot needs as a single table. */
    public float measureUnsplitWidth() {
        return sizer.unsplitWidth();
    }

    public PivotRenderResult render(PDDocument document) throws IOException {
        PivotSizer.Sized sized = sizer.size();
        CellWriter writer = new CellWriter(settings, sized.text, groups);
        Drawing drawing = new Drawing(document, writer, sized);

        if (settings.model.isEmpty()) {
            float endY = settings.noDataMessage == null ? settings.topOfPage() : drawing.noData();
            return drawing.result(endY);
        }
        // Scratch document for measuring; never saved.
        PDDocument scratch = new PDDocument();
        try {
            List<PanelMetrics> metrics = new RowMeasurer(writer, sized, scratch).measure();
            PagePlanner planner = new PagePlanner(writer);
            boolean overThenDown = settings.pageOrder == PageOrder.OVER_THEN_DOWN
                    && sized.layout.getPanelCount() > 1;
            float endY = overThenDown ? drawing.overThenDown(planner, metrics) : drawing.downThenOver(planner, metrics);
            return drawing.result(endY);
        } finally {
            scratch.close();
        }
    }

    /** State of one render. */
    private final class Drawing {

        private final PDDocument document;
        private final CellWriter writer;
        private final PivotSizer.Sized sized;
        private final DefaultPageProvider pageProvider;
        private final int pagesBefore;
        private int unplannedPageBreaks;

        Drawing(PDDocument document, CellWriter writer, PivotSizer.Sized sized) {
            this.document = document;
            this.writer = writer;
            this.sized = sized;
            this.pageProvider = new DefaultPageProvider(document, settings.pageSize);
            this.pagesBefore = document.getNumberOfPages();
        }

        PivotRenderResult result(float endY) {
            return new PivotRenderResult(sized.layout, document.getNumberOfPages() - pagesBefore, endY,
                    sized.text.fontScale(), unplannedPageBreaks);
        }

        float noData() throws IOException {
            PDPage page = pageProvider.createPage();
            BaseTable table = writer.noDataTable(document, page, pageProvider);
            float endY = table.draw();
            afterDraw(table, page);
            return endY;
        }

        /** Draws all rows of a panel before the next panel. */
        float downThenOver(PagePlanner planner, List<PanelMetrics> metrics) throws IOException {
            List<PanelSplitter.Panel> panels = sized.layout.getPanels();
            float endY = settings.topOfPage();
            PDPage page = null;
            for (int p = 0; p < panels.size(); p++) {
                PanelSplitter.Panel panel = panels.get(p);
                PagePlanner.PagePlan plan = planner.plan(Collections.singletonList(panel), metrics.get(p),
                        p == 0 ? Float.NaN : endY);
                List<RowPaginator.Block> blocks = plan.rows.getBlocks();
                for (int b = 0; b < blocks.size(); b++) {
                    boolean fresh = b > 0 || plan.rows.startsOnNewPage() || page == null;
                    if (page == null) {
                        page = pageProvider.createPage();
                    } else if (fresh) {
                        page = pageProvider.nextPage();
                    }
                    float yStart = fresh ? settings.topOfPage() : endY - settings.panelGap;
                    BaseTable table = writer.blockTable(document, page, pageProvider, yStart, sized.layout, panel,
                            blocks.get(b), plan.captionFor(panel, blocks.get(b)));
                    endY = table.draw();
                    page = afterDraw(table, page);
                }
            }
            return endY;
        }

        /** Draws all panels for a block of rows before the next block. */
        float overThenDown(PagePlanner planner, List<PanelMetrics> metrics) throws IOException {
            List<PanelSplitter.Panel> panels = sized.layout.getPanels();
            PagePlanner.PagePlan plan = planner.plan(panels, PanelMetrics.tallest(metrics), Float.NaN);
            if (plan.rows.getBlocks().size() == 1) {
                // Rows fit one page, so let panels share pages.
                return downThenOver(planner, metrics);
            }
            float endY = settings.topOfPage();
            PDPage page = null;
            for (RowPaginator.Block block : plan.rows.getBlocks()) {
                for (PanelSplitter.Panel panel : panels) {
                    page = page == null ? pageProvider.createPage() : pageProvider.nextPage();
                    BaseTable table = writer.blockTable(document, page, pageProvider, settings.topOfPage(),
                            sized.layout, panel, block, plan.captionFor(panel, block));
                    endY = table.draw();
                    page = afterDraw(table, page);
                }
            }
            return endY;
        }

        /** Counts page breaks Boxable made itself, or throws in strict mode. */
        private PDPage afterDraw(BaseTable table, PDPage startPage) {
            PDPage endPage = table.getCurrentPage();
            if (endPage != startPage) {
                unplannedPageBreaks++;
                if (settings.strictPagination) {
                    throw new PivotPaginationException("Boxable broke a planned pivot page itself, so the page after"
                            + " it opens without its row labels. A row is probably taller than a whole page: shorten"
                            + " its labels or values, or use a taller page size.");
                }
            }
            return endPage;
        }
    }
}
