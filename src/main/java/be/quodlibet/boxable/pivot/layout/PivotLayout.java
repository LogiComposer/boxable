package be.quodlibet.boxable.pivot.layout;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import be.quodlibet.boxable.pivot.PivotModel;
import be.quodlibet.boxable.pivot.PivotRecord;
import be.quodlibet.boxable.pivot.PivotSchema;

/**
 * Everything needed to render a pivot, resolved: both axes, the column and row
 * geometry, the panels, and an index for looking records up by intersection.
 */
public final class PivotLayout {

    private final PivotModel model;
    private final PivotAxis rowAxis;
    private final PivotAxis columnAxis;
    private final ColumnModel columns;
    private final RowModel rows;
    private final List<PanelSplitter.Panel> panels;
    /**
     * Records indexed by row leaf, then column leaf: one array per row that
     * has data, so a lookup is two array reads instead of building and hashing
     * a list of every label, once per drawn cell.
     */
    private final PivotRecord[][] byLeaf;
    private final PivotRecord[] totalsByLeaf;
    private final Map<List<String>, Integer> rowLeafIndex;
    private final Map<List<String>, Integer> columnLeafIndex;

    private PivotLayout(PivotModel model, PivotAxis rowAxis, PivotAxis columnAxis, ColumnModel columns,
            RowModel rows, List<PanelSplitter.Panel> panels) {
        this.model = model;
        this.rowAxis = rowAxis;
        this.columnAxis = columnAxis;
        this.columns = columns;
        this.rows = rows;
        this.panels = Collections.unmodifiableList(panels);
        this.rowLeafIndex = leafIndex(rowAxis);
        this.columnLeafIndex = leafIndex(columnAxis);
        this.byLeaf = new PivotRecord[rowAxis.getLeafCount()][];
        for (PivotRecord record : model.getDataRecords()) {
            Integer row = rowLeafIndex.get(record.getRowPath());
            Integer column = columnLeafIndex.get(record.getColumnPath());
            if (row == null || column == null) {
                continue;
            }
            if (byLeaf[row] == null) {
                byLeaf[row] = new PivotRecord[columnAxis.getLeafCount()];
            }
            byLeaf[row][column] = record;
        }
        this.totalsByLeaf = new PivotRecord[columnAxis.getLeafCount()];
        for (PivotRecord record : model.getTotalRecords()) {
            Integer column = columnLeafIndex.get(record.getColumnPath());
            if (column != null) {
                totalsByLeaf[column] = record;
            }
        }
    }

    public static PivotLayout build(PivotModel model, ColumnMetrics columnMetrics,
            RowModel.RowHeaderMetrics rowHeaderMetrics, boolean repeatItemLabels, String totalRowLabel,
            float printableWidth) {
        return build(model, columnMetrics, rowHeaderMetrics, repeatItemLabels, totalRowLabel, printableWidth,
                PivotAxis.UNLIMITED);
    }

    /** As above, refusing either axis more than {@code maxAxisLeaves} leaves. */
    public static PivotLayout build(PivotModel model, ColumnMetrics columnMetrics,
            RowModel.RowHeaderMetrics rowHeaderMetrics, boolean repeatItemLabels, String totalRowLabel,
            float printableWidth, int maxAxisLeaves) {
        PivotSchema schema = model.getSchema();

        Set<List<String>> rowPaths = new LinkedHashSet<List<String>>();
        Set<List<String>> columnPaths = new LinkedHashSet<List<String>>();
        for (PivotRecord record : model.getDataRecords()) {
            rowPaths.add(record.getRowPath());
            columnPaths.add(record.getColumnPath());
        }
        // A column that only ever appears in a total still deserves a place on the axis.
        for (PivotRecord record : model.getTotalRecords()) {
            columnPaths.add(record.getColumnPath());
        }

        PivotAxis rowAxis = PivotAxis.build(schema.getRowFields(), rowPaths, schema.getRowAxisDensity(),
                maxAxisLeaves);
        PivotAxis columnAxis = PivotAxis.build(schema.getColumnFields(), columnPaths,
                schema.getColumnAxisDensity(), maxAxisLeaves);

        ColumnModel columns = ColumnModel.build(columnAxis, schema.getMeasures(), columnMetrics);
        RowModel rows = RowModel.build(rowAxis, rowHeaderMetrics, repeatItemLabels,
                model.hasTotalRow() ? totalRowLabel : null);

        List<PanelSplitter.Panel> panels = PanelSplitter.split(columns, rows.getHeaderWidth(),
                printableWidth);

        return new PivotLayout(model, rowAxis, columnAxis, columns, rows, panels);
    }

    private static Map<List<String>, Integer> leafIndex(PivotAxis axis) {
        Map<List<String>, Integer> index = new HashMap<List<String>, Integer>(axis.getLeafCount() * 2);
        for (AxisNode leaf : axis.getLeaves()) {
            index.put(leaf.getPath(), leaf.getLeafIndex());
        }
        return index;
    }

    /** The record at one body row and measure column, or {@code null} where the data has none. */
    public PivotRecord recordAt(RowModel.RowEntry row, ColumnModel.LeafColumn column) {
        if (row.isTotalRow()) {
            return totalsByLeaf[column.getColumnLeaf().getLeafIndex()];
        }
        PivotRecord[] cells = byLeaf[row.getLeaf().getLeafIndex()];
        return cells == null ? null : cells[column.getColumnLeaf().getLeafIndex()];
    }

    /** The record at one intersection, or {@code null} where the data has none. */
    public PivotRecord recordAt(List<String> rowPath, List<String> columnPath) {
        Integer row = rowLeafIndex.get(rowPath);
        Integer column = columnLeafIndex.get(columnPath);
        if (row == null || column == null || byLeaf[row] == null) {
            return null;
        }
        return byLeaf[row][column];
    }

    /** The supplied total for one column, or {@code null} when none was sent. */
    public PivotRecord totalFor(List<String> columnPath) {
        Integer column = columnLeafIndex.get(columnPath);
        return column == null ? null : totalsByLeaf[column];
    }

    public PivotModel getModel() {
        return model;
    }

    public PivotAxis getRowAxis() {
        return rowAxis;
    }

    public PivotAxis getColumnAxis() {
        return columnAxis;
    }

    public ColumnModel getColumns() {
        return columns;
    }

    public RowModel getRows() {
        return rows;
    }

    public List<PanelSplitter.Panel> getPanels() {
        return panels;
    }

    public int getPanelCount() {
        return panels.size();
    }

    /** Full width of the pivot as a single table, before any splitting. */
    public float getUnsplitWidth() {
        return rows.getHeaderWidth() + columns.getTotalWidth();
    }
}
