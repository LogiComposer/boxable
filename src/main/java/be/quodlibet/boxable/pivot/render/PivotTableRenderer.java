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

/**
 * Turns a pivot model into drawn PDF tables.
 * <p>
 * The work is split across small package-private parts:
 * <ul>
 * <li>{@link RenderSettings}: an immutable, validated copy of the options and
 * theme, taken here;</li>
 * <li>{@link PivotSizer}: sizes columns and builds the layout, shrinking the
 * font when a column cannot fit;</li>
 * <li>{@link CellWriter}: what each cell shows and how it is styled, shared by
 * drawing and measuring;</li>
 * <li>{@link RowMeasurer} and {@link PagePlanner}: row heights, and which rows
 * go on which page.</li>
 * </ul>
 * The renderer itself only holds immutable parts, and each render keeps its
 * state to itself, so one renderer can render any number of times, and
 * changing the options or theme afterwards has no effect on it. Renders
 * should not run concurrently: Boxable's {@code FontUtils} keeps static,
 * unsynchronized caches that every render shares.
 */
public final class PivotTableRenderer {

    private final RenderSettings settings;
    private final PivotSizer sizer;
    private final RowGroupStyler groups;

    /**
     * @throws IllegalArgumentException
     *             if the options are inconsistent, for example margins that
     *             leave no room on the page, or a row group rule naming a
     *             field the schema lacks
     */
    public PivotTableRenderer(PivotRenderOptions options) {
        this.settings = new RenderSettings(options);
        this.sizer = new PivotSizer(settings);
        this.groups = new RowGroupStyler(settings.model, settings.theme);
    }

    /**
     * Width the pivot would need as a single table, used to choose a page size
     * before committing to one.
     */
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
        // Rows are measured on a scratch document that is never saved. It stays open
        // while planning, which measures caption heights on it as well, but holds no
        // rows: only measured heights survive measuring.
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

    /** One render: the document being drawn on, and what has happened so far. */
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

        /**
         * Every row of a panel before the next panel. A continuation panel
         * starts below the previous one when it has room, otherwise on a fresh
         * page; its later blocks each open a fresh page.
         */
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

        /**
         * Every panel for a block of rows before the next block. All panels
         * share the same blocks, cut from the tallest height of each row across
         * panels, and every page opens a fresh table at the top.
         */
        float overThenDown(PagePlanner planner, List<PanelMetrics> metrics) throws IOException {
            List<PanelSplitter.Panel> panels = sized.layout.getPanels();
            PagePlanner.PagePlan plan = planner.plan(panels, PanelMetrics.tallest(metrics), Float.NaN);
            if (plan.rows.getBlocks().size() == 1) {
                // Rows fit one page, so both orders print the same pages; keep panels sharing pages.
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

        /**
         * Every planned block is sized to fit its page, so Boxable should never
         * break one itself; when it does (a row taller than a page, or
         * measuring drifting from drawing), the new page would open without its
         * row labels. Such breaks are counted, or refused in strict mode.
         */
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
