package be.quodlibet.boxable.pivot.render;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;

import be.quodlibet.boxable.BaseTable;
import be.quodlibet.boxable.Cell;
import be.quodlibet.boxable.Row;
import be.quodlibet.boxable.page.PageProvider;
import be.quodlibet.boxable.pivot.PivotField;
import be.quodlibet.boxable.pivot.PivotMeasure;
import be.quodlibet.boxable.pivot.PivotRecord;
import be.quodlibet.boxable.pivot.PivotValue;
import be.quodlibet.boxable.pivot.layout.ColumnModel;
import be.quodlibet.boxable.pivot.layout.PanelSplitter;
import be.quodlibet.boxable.pivot.layout.PivotLayout;
import be.quodlibet.boxable.pivot.layout.RowModel;
import be.quodlibet.boxable.pivot.layout.RowPaginator;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.pivot.style.PivotTheme;

/**
 * Turns the pivot into Boxable tables, rows and cells: what each cell shows,
 * how it is styled and which rules it draws. Both drawing and measuring go
 * through here, so the two cannot drift apart. Immutable.
 * <p>
 * This composes ordinary {@link BaseTable} instances rather than subclassing
 * them. Boxable's drawing pipeline is entirely private below {@code draw()},
 * so subclassing would mean reimplementing row, cell, border and pagination
 * handling.
 */
final class CellWriter {

    private final RenderSettings settings;
    private final PivotTheme theme;
    private final PivotTextMetrics text;
    private final RowGroupStyler groups;
    private final List<String> ppeRuleIds;

    CellWriter(RenderSettings settings, PivotTextMetrics text, RowGroupStyler groups) {
        this.settings = settings;
        this.theme = settings.theme;
        this.text = text;
        this.groups = groups;
        this.ppeRuleIds = Collections.unmodifiableList(new ArrayList<String>(theme.getPpeRuleIds()));
    }

    RenderSettings settings() {
        return settings;
    }

    RowGroupStyler groups() {
        return groups;
    }

    List<String> ppeRuleIds() {
        return ppeRuleIds;
    }

    BaseTable newTable(PDDocument document, PDPage page, PageProvider<PDPage> pageProvider, float yStart,
            float width) throws IOException {
        BaseTable table = new BaseTable(yStart, settings.topOfPage(), settings.pageTopMargin,
                settings.pageBottomMargin, width, settings.margin, document, page, true, true, pageProvider);
        table.setFontSet(text.fontSet());
        return table;
    }

    /** One page's table: caption, column headers and one block of body rows. */
    BaseTable blockTable(PDDocument document, PDPage page, PageProvider<PDPage> pageProvider, float yStart,
            PivotLayout layout, PanelSplitter.Panel panel, RowPaginator.Block block, String caption)
            throws IOException {
        BaseTable table = newTable(document, page, pageProvider, yStart, panel.getTableWidth());
        writeCaption(table, panel, caption);
        writeColumnHeaders(table, layout, panel);
        List<RowModel.RowEntry> rows = layout.getRows().getRows();
        for (int i = block.getStart(); i < block.getEnd(); i++) {
            Row<PDPage> row = table.createRow(settings.rowHeight);
            writeRowHeader(row, table, layout, rows.get(i), i == block.getStart(), i == block.getEnd() - 1);
            writeRowValues(row, table, layout, panel, rows.get(i), i);
        }
        return table;
    }

    /**
     * A model with no records still prints something, so a reader can tell an
     * empty report from a missing one: the title, if any, over the message.
     */
    BaseTable noDataTable(PDDocument document, PDPage page, PageProvider<PDPage> pageProvider) throws IOException {
        float width = settings.printableWidth();
        BaseTable table = newTable(document, page, pageProvider, settings.topOfPage(), width);
        if (settings.title != null && !settings.title.isEmpty()) {
            addCell(table.createRow(settings.headerRowHeight), settings.title, width, width, theme.resolveCaption());
        }
        addCell(table.createRow(settings.rowHeight), settings.noDataMessage, width, width,
                theme.resolveRowHeader(0));
        return table;
    }

    /**
     * The caption is registered as a header row so that, should Boxable still
     * break a table (a single row taller than a page), the table reintroduces
     * itself on the new page.
     */
    private void writeCaption(BaseTable table, PanelSplitter.Panel panel, String caption) {
        if (caption.isEmpty()) {
            return;
        }
        Row<PDPage> row = table.createRow(settings.headerRowHeight);
        table.addHeaderRow(row);
        Cell<PDPage> cell = row.createCell(100f, caption);
        cell.setWidth(panel.getTableWidth());
        applyStyle(cell, theme.resolveCaption());
    }

    /**
     * The title, followed by where this page sits in the pivot: its row range
     * when the rows span several pages, and its columns when the pivot is
     * split into panels.
     */
    String caption(PanelSplitter.Panel panel, RowPaginator.Block block, int dataRows) {
        StringBuilder position = new StringBuilder();
        if (block != null) {
            int last = Math.min(block.getEnd(), dataRows);
            position.append("Rows ").append(block.getStart() + 1).append('–').append(last).append(" of ")
                    .append(dataRows);
        }
        String panelCaption = panel.getCaption();
        if (!panelCaption.isEmpty()) {
            position.append(position.length() == 0 ? "" : " · ").append(panelCaption);
        }
        String title = settings.title;
        if (title == null || title.isEmpty()) {
            return position.toString();
        }
        return position.length() == 0 ? title : title + "  (" + position + ")";
    }

    void writeColumnHeaders(BaseTable table, PivotLayout layout, PanelSplitter.Panel panel) {
        ColumnModel columns = layout.getColumns();
        RowModel rows = layout.getRows();
        int measureLevel = columns.getHeaderLevelCount() - 1;

        for (int level = 0; level < columns.getHeaderLevelCount(); level++) {
            Row<PDPage> row = table.createRow(settings.headerRowHeight);
            table.addHeaderRow(row);

            if (level == measureLevel) {
                // The row field labels sit directly above the data they describe.
                for (int i = 0; i < rows.getHeaderColumnCount(); i++) {
                    PivotField field = layout.getRowAxis().getFields().get(i);
                    addCell(row, field.getLabel(), rows.getHeaderWidth(i), table.getWidth(),
                            theme.resolveRowHeader(i));
                }
            } else {
                addCell(row, "", rows.getHeaderWidth(), table.getWidth(), theme.resolveRowHeader(0));
            }

            PivotStyle style = theme.resolveColumnHeader(level);
            for (ColumnModel.HeaderCell headerCell : columns.getHeaderLevels().get(level)) {
                float width = widthWithinPanel(headerCell, panel);
                if (width <= 0f) {
                    continue;
                }
                String label = panel.isContinuationOf(headerCell)
                        ? headerCell.getLabel() + " (cont.)"
                        : headerCell.getLabel();
                addCell(row, label, width, table.getWidth(), style);
            }
        }
    }

    /**
     * A header cell may straddle a panel boundary, in which case only the part
     * whose columns are on this panel is drawn, keeping the level's widths
     * equal to the leaf widths beneath it. Zero when none of it is here.
     */
    private static float widthWithinPanel(ColumnModel.HeaderCell headerCell, PanelSplitter.Panel panel) {
        float width = 0f;
        for (ColumnModel.LeafColumn column : headerCell.getSpannedColumns()) {
            if (panel.contains(column)) {
                width += column.getWidth();
            }
        }
        return width;
    }

    private void writeRowHeader(Row<PDPage> row, BaseTable table, PivotLayout layout, RowModel.RowEntry entry,
            boolean firstOnPage, boolean lastOnPage) {
        RowModel rows = layout.getRows();
        if (entry.isTotalRow()) {
            addCell(row, entry.getTotalLabel(), rows.getHeaderWidth(), table.getWidth(), totalLabelStyle());
            return;
        }
        for (int level = 0; level < rows.getHeaderColumnCount(); level++) {
            HeaderCell spec = headerCell(entry, level, firstOnPage, lastOnPage);
            Cell<PDPage> cell = addCell(row, spec.text, rows.getHeaderWidth(level), table.getWidth(), spec.style);
            spec.applyRules(cell);
        }
    }

    private void writeRowValues(Row<PDPage> row, BaseTable table, PivotLayout layout, PanelSplitter.Panel panel,
            RowModel.RowEntry entry, int rowIndex) {
        List<PivotStyle> groupBands = groups.bandsFor(entry);
        for (ColumnModel.LeafColumn column : panel.getColumns()) {
            DataCell spec = dataCell(layout, entry, column, rowIndex, groupBands);
            Cell<PDPage> cell = addCell(row, spec.text, column.getWidth(), table.getWidth(), spec.style);
            cell.setAlign(column.getMeasure().getAlign());
        }
    }

    PivotStyle totalLabelStyle() {
        return theme.resolveDataCell(null, 0, true, false, null).over(theme.resolveRowHeader(0));
    }

    /**
     * What one row header cell shows. Boxable has no rowspan, so a group's
     * label prints on its first row and the rows below it stay blank; the
     * first row of a page reprints every label whose group continues from the
     * page before, with the continued-label suffix, so no page starts with
     * blank labels.
     * <p>
     * Horizontal rules mark groups, not rows: the top rule only where a label
     * prints, the bottom rule only where the group ends at this level or the
     * page ends. Boxable already drops each row's top rule below the first,
     * relying on the bottom rule of the row above, so the rows of a group run
     * together as one block.
     */
    HeaderCell headerCell(RowModel.RowEntry entry, int level, boolean firstOnPage, boolean lastOnPage) {
        boolean starts = entry.printsLabel(level);
        String value = entry.getPath().get(level);
        String label = starts ? value : firstOnPage ? value + settings.continuedLabelSuffix : "";
        return new HeaderCell(label, groups.rowHeaderStyle(entry, level), starts || firstOnPage,
                entry.endsGroup(level) || lastOnPage);
    }

    /** What one data cell shows, and how it is styled. */
    DataCell dataCell(PivotLayout layout, RowModel.RowEntry entry, ColumnModel.LeafColumn column, int rowIndex,
            List<PivotStyle> groupBands) {
        PivotMeasure measure = column.getMeasure();
        PivotRecord record = layout.recordAt(entry, column);
        String value;
        boolean notAvailable;
        if (record == null) {
            // A dense axis manufactures intersections the data never had; they
            // are genuinely empty rather than an unavailable total.
            value = entry.isTotalRow() ? settings.notAvailablePlaceholder : "";
            notAvailable = entry.isTotalRow();
        } else {
            PivotValue measured = record.getMeasure(measure.getId());
            value = measured.format(measure.getFormatter(), settings.notAvailablePlaceholder);
            notAvailable = measured.isNotAvailable();
        }
        return new DataCell(value, theme.resolveDataCell(measure.getId(), rowIndex, entry.isTotalRow(),
                notAvailable, activePpeRules(record), groupBands));
    }

    private List<String> activePpeRules(PivotRecord record) {
        if (record == null || ppeRuleIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> active = new ArrayList<String>(2);
        for (String ruleId : ppeRuleIds) {
            if (record.isPpeActive(ruleId)) {
                active.add(ruleId);
            }
        }
        return active;
    }

    /**
     * Cells are created by percentage and then pinned to their exact width, so
     * rounding cannot accumulate across the fifty odd columns of a wide pivot.
     */
    Cell<PDPage> addCell(Row<PDPage> row, String value, float width, float tableWidth, PivotStyle style) {
        Cell<PDPage> cell = row.createCell(width / tableWidth * 100f, value == null ? "" : value);
        cell.setWidth(width);
        applyStyle(cell, style);
        return cell;
    }

    /**
     * Applies the style, then, only while the shrink-to-fit fallback is
     * active, overrides the font size with the scaled value; a style with no
     * explicit size would otherwise keep Boxable's own default.
     */
    private void applyStyle(Cell<PDPage> cell, PivotStyle style) {
        style.applyTo(cell, text.fontSet());
        if (text.fontScale() != 1f) {
            cell.setFontSize(text.fontSize(style));
        }
    }

    /** A row header cell's text, style and horizontal rules. */
    static final class HeaderCell {

        final String text;
        final PivotStyle style;
        final boolean top;
        final boolean bottom;

        HeaderCell(String text, PivotStyle style, boolean top, boolean bottom) {
            this.text = text;
            this.style = style;
            this.top = top;
            this.bottom = bottom;
        }

        void applyRules(Cell<PDPage> cell) {
            if (!top) {
                cell.setTopBorderStyle(null);
            }
            if (!bottom) {
                cell.setBottomBorderStyle(null);
            }
        }
    }

    /** A data cell's text and style. */
    static final class DataCell {

        final String text;
        final PivotStyle style;

        DataCell(String text, PivotStyle style) {
            this.text = text;
            this.style = style;
        }
    }
}
