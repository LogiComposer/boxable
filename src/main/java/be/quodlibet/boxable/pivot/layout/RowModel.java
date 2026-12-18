package be.quodlibet.boxable.pivot.layout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import be.quodlibet.boxable.pivot.PivotField;

/**
 * The row geometry of a pivot: the ordered row paths, the width of each row
 * header column, and which labels to print.
 * <p>
 * Boxable has no rowspan, so a label that spans several rows is produced by
 * printing it on the first row of its group and leaving the continuation rows
 * blank. {@link RowEntry#printsLabel(int)} decides that per row and level, and
 * {@link RowEntry#endsGroup(int)} marks the last row of each group, which is
 * the only row of the group that draws a bottom rule.
 */
public final class RowModel {

    private final PivotAxis axis;
    private final List<RowEntry> rows;
    private final float[] headerWidths;
    private final float headerWidth;

    private RowModel(PivotAxis axis, List<RowEntry> rows, float[] headerWidths) {
        this.axis = axis;
        this.rows = Collections.unmodifiableList(rows);
        this.headerWidths = headerWidths;
        float total = 0f;
        for (float width : headerWidths) {
            total += width;
        }
        this.headerWidth = total;
    }

    public static RowModel build(PivotAxis axis, RowHeaderMetrics metrics, boolean repeatItemLabels,
            String totalRowLabel) {
        List<RowEntry> rows = new ArrayList<RowEntry>();
        List<String> previous = null;
        for (AxisNode leaf : axis.getLeaves()) {
            List<String> path = leaf.getPath();
            rows.add(new RowEntry(leaf, path, labelFlags(path, previous, repeatItemLabels), false, null));
            previous = path;
        }
        markGroupEnds(rows, axis.getDepth());
        if (totalRowLabel != null) {
            boolean[] allEnd = new boolean[axis.getDepth()];
            Arrays.fill(allEnd, true);
            RowEntry total = new RowEntry(null, Collections.<String> emptyList(),
                    new boolean[axis.getDepth()], true, totalRowLabel);
            total.endsGroup = allEnd;
            rows.add(total);
        }
        return new RowModel(axis, rows, headerWidths(axis, metrics));
    }

    /**
     * A row ends its group at a level when the next row has a different value
     * at that level or any level above it, or when there is no next data row.
     * This is independent of {@code repeatItemLabels}, so groups stay visible
     * even when every label is printed.
     */
    private static void markGroupEnds(List<RowEntry> rows, int depth) {
        for (int i = 0; i < rows.size(); i++) {
            List<String> path = rows.get(i).getPath();
            List<String> next = i + 1 < rows.size() ? rows.get(i + 1).getPath() : null;
            boolean[] ends = new boolean[depth];
            boolean outerChanged = next == null;
            for (int level = 0; level < depth; level++) {
                if (!outerChanged && !path.get(level).equals(next.get(level))) {
                    outerChanged = true;
                }
                ends[level] = outerChanged;
            }
            rows.get(i).endsGroup = ends;
        }
    }

    /**
     * A label prints when its own value changes, and also whenever any level
     * above it changed, so a new outer group restarts every inner label.
     */
    private static boolean[] labelFlags(List<String> path, List<String> previous, boolean repeatItemLabels) {
        boolean[] flags = new boolean[path.size()];
        boolean outerChanged = false;
        for (int level = 0; level < path.size(); level++) {
            if (repeatItemLabels || previous == null || outerChanged
                    || !path.get(level).equals(previous.get(level))) {
                flags[level] = true;
                outerChanged = true;
            }
        }
        return flags;
    }

    private static float[] headerWidths(PivotAxis axis, RowHeaderMetrics metrics) {
        float[] widths = new float[axis.getDepth()];
        for (int level = 0; level < axis.getDepth(); level++) {
            Set<String> values = new LinkedHashSet<String>();
            for (AxisNode node : axis.getNodesAtLevel(level)) {
                values.add(node.getValue());
            }
            widths[level] = metrics.rowHeaderWidth(axis.getFields().get(level), level,
                    new ArrayList<String>(values));
        }
        return widths;
    }

    public PivotAxis getAxis() {
        return axis;
    }

    /** Data rows in display order, followed by the total row when there is one. */
    public List<RowEntry> getRows() {
        return rows;
    }

    public int getHeaderColumnCount() {
        return headerWidths.length;
    }

    public float getHeaderWidth(int level) {
        return headerWidths[level];
    }

    /** Combined width of the row header columns, repeated on every panel. */
    public float getHeaderWidth() {
        return headerWidth;
    }

    /** Supplies the width of each row header column. */
    public interface RowHeaderMetrics {

        float rowHeaderWidth(PivotField field, int level, List<String> values);
    }

    /** One body row: either a row path, or the trailing total row. */
    public static final class RowEntry {

        private final AxisNode leaf;
        private final List<String> path;
        private final boolean[] printLabel;
        private final boolean totalRow;
        private final String totalLabel;
        private boolean[] endsGroup;

        RowEntry(AxisNode leaf, List<String> path, boolean[] printLabel, boolean totalRow,
                String totalLabel) {
            this.leaf = leaf;
            this.path = Collections.unmodifiableList(path);
            this.printLabel = printLabel;
            this.totalRow = totalRow;
            this.totalLabel = totalLabel;
        }

        public AxisNode getLeaf() {
            return leaf;
        }

        public List<String> getPath() {
            return path;
        }

        /** False on a continuation row, where the label above it still applies. */
        public boolean printsLabel(int level) {
            return printLabel[level];
        }

        /**
         * True on the last row of this row's group at the given level, the only
         * row of the group that closes it with a bottom rule.
         */
        public boolean endsGroup(int level) {
            return endsGroup[level];
        }

        public boolean isTotalRow() {
            return totalRow;
        }

        /** Set only on the total row, where it spans the row header columns. */
        public String getTotalLabel() {
            return totalLabel;
        }

        @Override
        public String toString() {
            return totalRow ? totalLabel : path.toString();
        }
    }
}
