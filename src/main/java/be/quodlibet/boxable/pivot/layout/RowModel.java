package be.quodlibet.boxable.pivot.layout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import be.quodlibet.boxable.pivot.PivotField;

/**
 * Row layout of a pivot: row paths, row header widths and which labels print.
 * Boxable has no rowspan, so a group label prints on its first row only.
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

    /** A row ends a group when the next row differs at that level or above. */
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

    /** A label prints when its value or any outer value changes. */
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

    /** Data rows, then the total row if there is one. */
    public List<RowEntry> getRows() {
        return rows;
    }

    public int getHeaderColumnCount() {
        return headerWidths.length;
    }

    public float getHeaderWidth(int level) {
        return headerWidths[level];
    }

    /** Total width of the row header columns. */
    public float getHeaderWidth() {
        return headerWidth;
    }

    public interface RowHeaderMetrics {

        float rowHeaderWidth(PivotField field, int level, List<String> values);
    }

    /** One body row: a row path or the total row. */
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

        /** False when the label above still applies. */
        public boolean printsLabel(int level) {
            return printLabel[level];
        }

        /** True on the last row of the group at this level. */
        public boolean endsGroup(int level) {
            return endsGroup[level];
        }

        public boolean isTotalRow() {
            return totalRow;
        }

        /** Set only on the total row. */
        public String getTotalLabel() {
            return totalLabel;
        }

        @Override
        public String toString() {
            return totalRow ? totalLabel : path.toString();
        }
    }
}
