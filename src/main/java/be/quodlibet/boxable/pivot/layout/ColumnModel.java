package be.quodlibet.boxable.pivot.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import be.quodlibet.boxable.pivot.PivotMeasure;

/**
 * The column geometry of a pivot: the ordered leaf columns, the blocks they
 * group into, and the header matrix above them.
 * <p>
 * Boxable does not cross check widths between rows, and the last cell of a row
 * has its border stretched to the table edge while its content is not, so a
 * header level whose widths do not sum to the widths below it misaligns
 * silently. Every header cell's width is therefore computed <em>as</em> the sum
 * of the leaf widths it spans, which makes the invariant hold by construction
 * rather than by care.
 */
public final class ColumnModel {

    private final PivotAxis axis;
    private final List<PivotMeasure> measures;
    private final List<LeafColumn> leafColumns;
    private final List<ColumnBlock> blocks;
    private final List<List<HeaderCell>> headerLevels;
    private final float totalWidth;

    private ColumnModel(PivotAxis axis, List<PivotMeasure> measures, List<LeafColumn> leafColumns,
            List<ColumnBlock> blocks, List<List<HeaderCell>> headerLevels, float totalWidth) {
        this.axis = axis;
        this.measures = Collections.unmodifiableList(measures);
        this.leafColumns = Collections.unmodifiableList(leafColumns);
        this.blocks = Collections.unmodifiableList(blocks);
        this.headerLevels = Collections.unmodifiableList(headerLevels);
        this.totalWidth = totalWidth;
    }

    public static ColumnModel build(PivotAxis axis, List<PivotMeasure> measures, ColumnMetrics metrics) {
        List<LeafColumn> leafColumns = new ArrayList<LeafColumn>();
        List<ColumnBlock> blocks = new ArrayList<ColumnBlock>();

        for (AxisNode leaf : axis.getLeaves()) {
            List<LeafColumn> blockColumns = new ArrayList<LeafColumn>(measures.size());
            for (PivotMeasure measure : measures) {
                LeafColumn column = new LeafColumn(leaf, measure, leafColumns.size(),
                        metrics.leafWidth(leaf, measure));
                leafColumns.add(column);
                blockColumns.add(column);
            }
            blocks.add(new ColumnBlock(leaf, blockColumns));
        }

        widenForMeasureLabels(leafColumns, axis.getDepth(), metrics);
        widenForNodeLabels(axis, leafColumns, measures.size(), metrics);

        List<List<HeaderCell>> headerLevels = buildHeaderMatrix(axis, measures, leafColumns);

        float totalWidth = 0f;
        for (LeafColumn column : leafColumns) {
            totalWidth += column.getWidth();
        }
        return new ColumnModel(axis, measures, leafColumns, blocks, headerLevels, totalWidth);
    }

    /**
     * The measure label sits directly over its own column, so it widens only
     * that one, up to the point where the column would exceed the configured
     * maximum; beyond that the label is left to wrap instead of growing the
     * column further.
     */
    private static void widenForMeasureLabels(List<LeafColumn> leafColumns, int measureLevel,
            ColumnMetrics metrics) {
        for (LeafColumn column : leafColumns) {
            String label = column.getMeasure().getLabel();
            float singleLine = metrics.headerLabelWidth(label, measureLevel);
            float target = widenTarget(singleLine, column.getWidth(), 1, label, measureLevel, metrics);
            if (target > column.getWidth()) {
                column.setWidth(target);
            }
        }
    }

    /**
     * A node's label sits over every leaf beneath it, so a label wider than the
     * span is absorbed by spreading the shortfall across those leaves, up to
     * the point where the span could hold the label on one line within each
     * leaf's maximum width; beyond that the label is left to wrap in the
     * header cell instead of widening the columns without limit. Levels are
     * walked deepest first, because widening a deep node also widens its
     * ancestors' spans.
     */
    private static void widenForNodeLabels(PivotAxis axis, List<LeafColumn> leafColumns, int measureCount,
            ColumnMetrics metrics) {
        for (int level = axis.getDepth() - 1; level >= 0; level--) {
            for (AxisNode node : axis.getNodesAtLevel(level)) {
                List<LeafColumn> spanned = columnsUnder(node, leafColumns, measureCount);
                if (spanned.isEmpty()) {
                    continue;
                }
                float singleLine = metrics.headerLabelWidth(node.getValue(), level);
                float actual = sumWidth(spanned);
                float target = widenTarget(singleLine, actual, spanned.size(), node.getValue(), level, metrics);
                if (target <= actual) {
                    continue;
                }
                float share = (target - actual) / spanned.size();
                for (LeafColumn column : spanned) {
                    column.setWidth(column.getWidth() + share);
                }
            }
        }
    }

    /**
     * Widens to fit the label on one line only while every leaf in the span
     * would stay within its maximum width; past that point widening stops at
     * the label's widest word (or the span's current width, if that is
     * already wider), and the header cell wraps the remaining text.
     */
    private static float widenTarget(float singleLineWidth, float currentWidth, int leafCount, String label,
            int level, ColumnMetrics metrics) {
        if (singleLineWidth <= leafCount * metrics.maxColumnWidth()) {
            return singleLineWidth;
        }
        return Math.max(metrics.headerMinWidth(label, level), currentWidth);
    }

    private static List<List<HeaderCell>> buildHeaderMatrix(PivotAxis axis, List<PivotMeasure> measures,
            List<LeafColumn> leafColumns) {
        List<List<HeaderCell>> levels = new ArrayList<List<HeaderCell>>();
        for (int level = 0; level < axis.getDepth(); level++) {
            List<HeaderCell> cells = new ArrayList<HeaderCell>();
            for (AxisNode node : axis.getNodesAtLevel(level)) {
                List<LeafColumn> spanned = columnsUnder(node, leafColumns, measures.size());
                cells.add(new HeaderCell(node.getValue(), sumWidth(spanned), level, node, null, spanned));
            }
            levels.add(Collections.unmodifiableList(cells));
        }

        List<HeaderCell> measureCells = new ArrayList<HeaderCell>();
        for (LeafColumn column : leafColumns) {
            measureCells.add(new HeaderCell(column.getMeasure().getLabel(), column.getWidth(),
                    axis.getDepth(), column.getColumnLeaf(), column.getMeasure(),
                    Collections.singletonList(column)));
        }
        levels.add(Collections.unmodifiableList(measureCells));
        return levels;
    }

    private static List<LeafColumn> columnsUnder(AxisNode node, List<LeafColumn> leafColumns,
            int measureCount) {
        int from = node.getLeafIndex() * measureCount;
        int to = from + node.getLeafCount() * measureCount;
        return leafColumns.subList(from, to);
    }

    private static float sumWidth(List<LeafColumn> columns) {
        float total = 0f;
        for (LeafColumn column : columns) {
            total += column.getWidth();
        }
        return total;
    }

    public PivotAxis getAxis() {
        return axis;
    }

    public List<PivotMeasure> getMeasures() {
        return measures;
    }

    /** Every measure column, left to right. */
    public List<LeafColumn> getLeafColumns() {
        return leafColumns;
    }

    /** One block per column leaf; the unit that panel splitting keeps together. */
    public List<ColumnBlock> getBlocks() {
        return blocks;
    }

    /**
     * The header rows, outermost field first, with the measure labels last.
     * Always {@code axis.getDepth() + 1} levels.
     */
    public List<List<HeaderCell>> getHeaderLevels() {
        return headerLevels;
    }

    public int getHeaderLevelCount() {
        return headerLevels.size();
    }

    public float getTotalWidth() {
        return totalWidth;
    }

    /** One measure column: a column leaf crossed with a measure. */
    public static final class LeafColumn {

        private final AxisNode columnLeaf;
        private final PivotMeasure measure;
        private final int index;
        private float width;

        LeafColumn(AxisNode columnLeaf, PivotMeasure measure, int index, float width) {
            this.columnLeaf = columnLeaf;
            this.measure = measure;
            this.index = index;
            this.width = width;
        }

        public AxisNode getColumnLeaf() {
            return columnLeaf;
        }

        public PivotMeasure getMeasure() {
            return measure;
        }

        public int getIndex() {
            return index;
        }

        public float getWidth() {
            return width;
        }

        void setWidth(float width) {
            this.width = width;
        }

        @Override
        public String toString() {
            return columnLeaf.getPath() + "/" + measure.getId();
        }
    }

    /** One column leaf together with all its measures. */
    public static final class ColumnBlock {

        private final AxisNode leaf;
        private final List<LeafColumn> columns;

        ColumnBlock(AxisNode leaf, List<LeafColumn> columns) {
            this.leaf = leaf;
            this.columns = Collections.unmodifiableList(columns);
        }

        public AxisNode getLeaf() {
            return leaf;
        }

        public List<LeafColumn> getColumns() {
            return columns;
        }

        public float getWidth() {
            return sumWidth(columns);
        }

        @Override
        public String toString() {
            return leaf.getPath().toString();
        }
    }

    /** One cell of the header matrix. */
    public static final class HeaderCell {

        private final String label;
        private final float width;
        private final int level;
        private final AxisNode node;
        private final PivotMeasure measure;
        private final List<LeafColumn> spannedColumns;

        HeaderCell(String label, float width, int level, AxisNode node, PivotMeasure measure,
                List<LeafColumn> spannedColumns) {
            this.label = label;
            this.width = width;
            this.level = level;
            this.node = node;
            this.measure = measure;
            this.spannedColumns = Collections.unmodifiableList(
                    new ArrayList<LeafColumn>(spannedColumns));
        }

        public String getLabel() {
            return label;
        }

        public float getWidth() {
            return width;
        }

        public int getLevel() {
            return level;
        }

        public AxisNode getNode() {
            return node;
        }

        /** Set only on the measure label level. */
        public PivotMeasure getMeasure() {
            return measure;
        }

        public List<LeafColumn> getSpannedColumns() {
            return spannedColumns;
        }

        @Override
        public String toString() {
            return label + "(" + width + ")";
        }
    }
}
