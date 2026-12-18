package be.quodlibet.boxable.pivot.render;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;

import be.quodlibet.boxable.BaseTable;
import be.quodlibet.boxable.Cell;
import be.quodlibet.boxable.Row;
import be.quodlibet.boxable.line.LineStyle;
import be.quodlibet.boxable.page.DefaultPageProvider;
import be.quodlibet.boxable.pivot.layout.ColumnModel;
import be.quodlibet.boxable.pivot.layout.PanelSplitter;
import be.quodlibet.boxable.pivot.layout.PivotLayout;
import be.quodlibet.boxable.pivot.layout.RowModel;
import be.quodlibet.boxable.pivot.style.PivotStyle;

/**
 * Measures row heights for page planning without building the pivot's rows.
 * A row is as tall as its tallest cell, and:
 * <ul>
 * <li>row header cells are the same on every panel, and repeat the same few
 * labels, so each distinct (level, label, style, rules) is measured once and
 * cached;</li>
 * <li>a data cell never wraps, because its column was sized to its widest
 * value, so its height depends only on its style: measured once per measure
 * and column width. Only a column whose widest value may not fit (a fixed
 * width, the maximum width clamp, or a bolder flagged style) is measured cell
 * by cell.</li>
 * </ul>
 * Each measurement builds one cell on a scratch table and clears it straight
 * away, so memory stays flat however many rows the pivot has. One measurer
 * serves one render; any drift from drawing is caught after each table draws.
 */
final class RowMeasurer {

    private final RenderSettings settings;
    private final CellWriter writer;
    private final PivotSizer.Sized sized;
    private final PDDocument scratch;
    private final PDPage page;
    private final BaseTable table;
    private final Map<String, Float> cache = new HashMap<String, Float>();

    /** @param scratch a document that is never saved; the caller closes it */
    RowMeasurer(CellWriter writer, PivotSizer.Sized sized, PDDocument scratch) throws IOException {
        this.settings = writer.settings();
        this.writer = writer;
        this.sized = sized;
        this.scratch = scratch;
        this.page = new PDPage(settings.pageSize);
        scratch.addPage(page);
        this.table = scratchTable(settings.printableWidth());
    }

    private BaseTable scratchTable(float width) throws IOException {
        return writer.newTable(scratch, page, new DefaultPageProvider(scratch, settings.pageSize),
                settings.topOfPage(), width);
    }

    List<PanelMetrics> measure() throws IOException {
        PivotLayout layout = sized.layout;
        List<RowModel.RowEntry> rows = layout.getRows().getRows();
        float[] header = new float[rows.size()];
        float[] headerFirst = new float[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            header[i] = rowHeaderHeight(layout, rows.get(i), false);
            headerFirst[i] = rowHeaderHeight(layout, rows.get(i), true);
        }

        List<PanelMetrics> metrics = new ArrayList<PanelMetrics>();
        for (PanelSplitter.Panel panel : layout.getPanels()) {
            float data = settings.rowHeight;
            List<ColumnModel.LeafColumn> mayWrap = new ArrayList<ColumnModel.LeafColumn>();
            for (ColumnModel.LeafColumn column : panel.getColumns()) {
                float[] bounds = dataCellBounds(column);
                data = Math.max(data, bounds[0]);
                if (sized.widestValue(column) + bounds[1] > column.getWidth()) {
                    mayWrap.add(column);
                }
            }
            float[] heights = new float[rows.size()];
            float[] firstHeights = new float[rows.size()];
            for (int i = 0; i < rows.size(); i++) {
                float cells = data;
                if (!mayWrap.isEmpty()) {
                    List<PivotStyle> bands = writer.groups().bandsFor(rows.get(i));
                    for (ColumnModel.LeafColumn column : mayWrap) {
                        CellWriter.DataCell cell = writer.dataCell(layout, rows.get(i), column, i, bands);
                        cells = Math.max(cells, cellHeight(cell.text, column.getWidth(), cell.style, true, true));
                    }
                }
                heights[i] = Math.max(cells, header[i]);
                firstHeights[i] = Math.max(cells, headerFirst[i]);
            }
            float[] levels = headerLevels(layout, panel);
            metrics.add(new PanelMetrics(this, panel.getTableWidth(), levels[0], levels[1], heights, firstHeights,
                    layout.getRowAxis().getLeafCount(), null));
        }
        return metrics;
    }

    /**
     * The tallest row header cell of a row, measured with the bottom rule
     * present: whether the row ends a page is not known yet, and assuming the
     * rule can only overestimate.
     */
    private float rowHeaderHeight(PivotLayout layout, RowModel.RowEntry entry, boolean firstOnPage) {
        RowModel rows = layout.getRows();
        if (entry.isTotalRow()) {
            return cached("total|" + entry.getTotalLabel(), entry.getTotalLabel(), rows.getHeaderWidth(),
                    writer.totalLabelStyle(), true, true);
        }
        float tallest = 0f;
        for (int level = 0; level < rows.getHeaderColumnCount(); level++) {
            CellWriter.HeaderCell cell = writer.headerCell(entry, level, firstOnPage, true);
            String key = level + "|" + cell.top + "|" + writer.groups().key(entry, level) + "|" + cell.text;
            tallest = Math.max(tallest, cached(key, cell.text, rows.getHeaderWidth(level), cell.style, cell.top,
                    true));
        }
        return tallest;
    }

    /**
     * For one column: the tallest single-line data cell any layer of the theme
     * can produce, and the widest horizontal padding plus borders, which
     * together with the widest value says whether a value may wrap.
     */
    private float[] dataCellBounds(ColumnModel.LeafColumn column) {
        String key = "data|" + column.getMeasure().getId() + "|" + column.getWidth();
        Float height = cache.get(key);
        Float padding = cache.get(key + "|pad");
        if (height == null) {
            float tallest = 0f;
            float widestPadding = 0f;
            for (PivotStyle style : candidateDataStyles(column.getMeasure().getId())) {
                Cell<PDPage> cell = scratchCell("0", column.getWidth(), style, true, true);
                tallest = Math.max(tallest, cell.getCellHeight());
                widestPadding = Math.max(widestPadding, cell.getLeftPadding() + cell.getRightPadding()
                        + borderWidth(cell.getLeftBorder()) + borderWidth(cell.getRightBorder()));
                table.getRows().clear();
            }
            height = tallest;
            padding = widestPadding;
            cache.put(key, height);
            cache.put(key + "|pad", padding);
        }
        return new float[] { height, padding };
    }

    /** Every layer a data cell of this measure can resolve to, one at a time and all together. */
    private List<PivotStyle> candidateDataStyles(String measureId) {
        List<String> ppeRuleIds = writer.ppeRuleIds();
        List<List<String>> ppeSets = new ArrayList<List<String>>();
        ppeSets.add(Collections.<String> emptyList());
        for (String rule : ppeRuleIds) {
            ppeSets.add(Collections.singletonList(rule));
        }
        ppeSets.add(ppeRuleIds);
        List<PivotStyle> allBands = writer.groups().allBandStyles();
        List<List<PivotStyle>> bandSets = new ArrayList<List<PivotStyle>>();
        bandSets.add(Collections.<PivotStyle> emptyList());
        for (PivotStyle band : allBands) {
            bandSets.add(Collections.singletonList(band));
        }
        bandSets.add(allBands);

        List<PivotStyle> styles = new ArrayList<PivotStyle>();
        for (int band = 0; band < 2; band++) {
            for (boolean total : new boolean[] { false, true }) {
                for (boolean na : new boolean[] { false, true }) {
                    for (List<String> ppe : ppeSets) {
                        for (List<PivotStyle> bands : bandSets) {
                            styles.add(settings.theme.resolveDataCell(measureId, band, total, na, ppe, bands));
                        }
                    }
                }
            }
        }
        return styles;
    }

    /** Header levels' combined height, and the last level's, for this panel. */
    private float[] headerLevels(PivotLayout layout, PanelSplitter.Panel panel) throws IOException {
        BaseTable headerTable = scratchTable(panel.getTableWidth());
        writer.writeColumnHeaders(headerTable, layout, panel);
        float levels = 0f;
        float last = 0f;
        for (Row<PDPage> row : headerTable.getRows()) {
            last = row.getHeight();
            levels += last;
        }
        return new float[] { levels, last };
    }

    float captionHeight(String caption, float width) {
        // The caption row is created at the header row height, so that is its floor, not the body's.
        String key = "caption|" + width + "|" + caption;
        Float height = cache.get(key);
        if (height == null) {
            height = Math.max(settings.headerRowHeight,
                    cellHeight(caption, width, settings.theme.resolveCaption(), true, true));
            cache.put(key, height);
        }
        return height;
    }

    private float cached(String key, String text, float width, PivotStyle style, boolean top, boolean bottom) {
        Float height = cache.get(key);
        if (height == null) {
            height = cellHeight(text, width, style, top, bottom);
            cache.put(key, height);
        }
        return height;
    }

    private float cellHeight(String text, float width, PivotStyle style, boolean top, boolean bottom) {
        float height = Math.max(settings.rowHeight, scratchCell(text, width, style, top, bottom).getCellHeight());
        table.getRows().clear();
        return height;
    }

    private Cell<PDPage> scratchCell(String text, float width, PivotStyle style, boolean top, boolean bottom) {
        Row<PDPage> row = table.createRow(settings.rowHeight);
        Cell<PDPage> cell = writer.addCell(row, text, width, table.getWidth(), style);
        new CellWriter.HeaderCell(text, style, top, bottom).applyRules(cell);
        return cell;
    }

    private static float borderWidth(LineStyle border) {
        return border == null ? 0f : border.getWidth();
    }
}
