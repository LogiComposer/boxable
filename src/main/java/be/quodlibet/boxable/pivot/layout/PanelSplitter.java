package be.quodlibet.boxable.pivot.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import be.quodlibet.boxable.pivot.PivotTooWideException;

/** Splits a pivot wider than the page into panels, keeping column groups together where they fit. */
public final class PanelSplitter {

    private PanelSplitter() {
    }

    public static List<Panel> split(ColumnModel columns, float rowHeaderWidth, float printableWidth) {
        float availableForColumns = printableWidth - rowHeaderWidth;
        List<ColumnModel.ColumnBlock> blocks = columns.getBlocks();

        if (blocks.isEmpty()) {
            return Collections.emptyList();
        }
        if (availableForColumns <= 0f) {
            throw new PivotTooWideException("The row header columns alone need " + rowHeaderWidth
                    + "pt, which leaves no room on a " + printableWidth
                    + "pt page; use a larger page size or fewer row fields");
        }

        List<Group> groups = topLevelGroups(columns, blocks, availableForColumns);
        groups = splitOversizedBlocks(groups, printableWidth, availableForColumns);

        List<Panel> panels = new ArrayList<Panel>();
        List<ColumnModel.LeafColumn> current = new ArrayList<ColumnModel.LeafColumn>();
        float currentWidth = 0f;

        for (Group group : groups) {
            if (!current.isEmpty() && currentWidth + group.width > availableForColumns) {
                panels.add(new Panel(panels.size(), current, currentWidth, rowHeaderWidth));
                current = new ArrayList<ColumnModel.LeafColumn>();
                currentWidth = 0f;
            }
            current.addAll(group.columns);
            currentWidth += group.width;
        }
        if (!current.isEmpty()) {
            panels.add(new Panel(panels.size(), current, currentWidth, rowHeaderWidth));
        }

        for (Panel panel : panels) {
            panel.setTotal(panels.size(), blocks.size());
        }
        return panels;
    }

    /** Top-level column groups; a group too wide for one panel is expanded into its children. */
    private static List<Group> topLevelGroups(ColumnModel columns, List<ColumnModel.ColumnBlock> blocks,
            float availableForColumns) {
        List<Group> groups = new ArrayList<Group>();
        if (columns.getAxis().getDepth() == 0) {
            for (ColumnModel.ColumnBlock block : blocks) {
                groups.add(new Group(block.getColumns(), block.getWidth()));
            }
            return groups;
        }
        for (AxisNode node : columns.getAxis().getNodesAtLevel(0)) {
            appendFlattened(node, blocks, availableForColumns, groups);
        }
        return groups;
    }

    private static void appendFlattened(AxisNode node, List<ColumnModel.ColumnBlock> blocks,
            float availableForColumns, List<Group> into) {
        List<ColumnModel.ColumnBlock> span = blocks.subList(node.getLeafIndex(),
                node.getLeafIndex() + node.getLeafCount());
        float width = sumWidth(span);

        if (width <= availableForColumns || node.isLeaf()) {
            List<ColumnModel.LeafColumn> columns = new ArrayList<ColumnModel.LeafColumn>();
            for (ColumnModel.ColumnBlock block : span) {
                columns.addAll(block.getColumns());
            }
            into.add(new Group(columns, width));
            return;
        }
        for (AxisNode child : node.getChildren()) {
            appendFlattened(child, blocks, availableForColumns, into);
        }
    }

    private static float sumWidth(List<ColumnModel.ColumnBlock> blocks) {
        float total = 0f;
        for (ColumnModel.ColumnBlock block : blocks) {
            total += block.getWidth();
        }
        return total;
    }

    /** Divides a block wider than a panel across panels; throws if one measure column cannot fit. */
    private static List<Group> splitOversizedBlocks(List<Group> groups, float printableWidth,
            float availableForColumns) {
        List<Group> result = new ArrayList<Group>(groups.size());
        for (Group group : groups) {
            if (group.width <= availableForColumns) {
                result.add(group);
                continue;
            }
            List<ColumnModel.LeafColumn> current = new ArrayList<ColumnModel.LeafColumn>();
            float currentWidth = 0f;
            for (ColumnModel.LeafColumn column : group.columns) {
                if (column.getWidth() > availableForColumns) {
                    throw new PivotTooWideException("Column " + column.getColumnLeaf().getPath() + " measure '"
                            + column.getMeasure().getLabel() + "' needs " + column.getWidth()
                            + "pt but only " + availableForColumns + "pt remains after the row headers on a "
                            + printableWidth + "pt page; use a larger page size or narrower columns");
                }
                if (!current.isEmpty() && currentWidth + column.getWidth() > availableForColumns) {
                    result.add(new Group(current, currentWidth));
                    current = new ArrayList<ColumnModel.LeafColumn>();
                    currentWidth = 0f;
                }
                current.add(column);
                currentWidth += column.getWidth();
            }
            if (!current.isEmpty()) {
                result.add(new Group(current, currentWidth));
            }
        }
        return result;
    }

    /** A run of columns packed as one unit. */
    private static final class Group {

        private final List<ColumnModel.LeafColumn> columns;
        private final float width;

        Group(List<ColumnModel.LeafColumn> columns, float width) {
            this.columns = columns;
            this.width = width;
        }
    }

    /** One report table: the row headers plus a slice of the columns. */
    public static final class Panel {

        private final int index;
        private final List<ColumnModel.ColumnBlock> blocks;
        private final List<ColumnModel.LeafColumn> columns;
        private final float columnsWidth;
        private final float rowHeaderWidth;
        private final int firstColumnIndex;
        private final int lastColumnIndex;
        private int total;
        private int totalBlockCount;

        Panel(int index, List<ColumnModel.LeafColumn> columns, float columnsWidth, float rowHeaderWidth) {
            this.index = index;
            this.columns = Collections.unmodifiableList(new ArrayList<ColumnModel.LeafColumn>(columns));
            this.blocks = Collections.unmodifiableList(blocksOf(this.columns));
            this.columnsWidth = columnsWidth;
            this.rowHeaderWidth = rowHeaderWidth;
            this.firstColumnIndex = this.columns.isEmpty() ? -1 : this.columns.get(0).getIndex();
            this.lastColumnIndex = this.columns.isEmpty() ? -1
                    : this.columns.get(this.columns.size() - 1).getIndex();
        }

        private static List<ColumnModel.ColumnBlock> blocksOf(List<ColumnModel.LeafColumn> columns) {
            List<ColumnModel.ColumnBlock> blocks = new ArrayList<ColumnModel.ColumnBlock>();
            List<ColumnModel.LeafColumn> run = new ArrayList<ColumnModel.LeafColumn>();
            for (ColumnModel.LeafColumn column : columns) {
                if (!run.isEmpty() && run.get(0).getColumnLeaf() != column.getColumnLeaf()) {
                    blocks.add(new ColumnModel.ColumnBlock(run.get(0).getColumnLeaf(), run));
                    run = new ArrayList<ColumnModel.LeafColumn>();
                }
                run.add(column);
            }
            if (!run.isEmpty()) {
                blocks.add(new ColumnModel.ColumnBlock(run.get(0).getColumnLeaf(), run));
            }
            return blocks;
        }

        void setTotal(int total, int totalBlockCount) {
            this.total = total;
            this.totalBlockCount = totalBlockCount;
        }

        public int getIndex() {
            return index;
        }

        public int getTotal() {
            return total;
        }

        /** Column leaves on this panel; a divided leaf holds only its share. */
        public List<ColumnModel.ColumnBlock> getBlocks() {
            return blocks;
        }

        public List<ColumnModel.LeafColumn> getColumns() {
            return columns;
        }

        /** Panels hold contiguous columns, so an index range check is enough. */
        public boolean contains(ColumnModel.LeafColumn column) {
            int i = column.getIndex();
            return i >= firstColumnIndex && i <= lastColumnIndex;
        }

        /** True when part of the header cell is on an earlier panel. */
        public boolean isContinuationOf(ColumnModel.HeaderCell headerCell) {
            List<ColumnModel.LeafColumn> spanned = headerCell.getSpannedColumns();
            return !spanned.isEmpty() && spanned.get(0).getIndex() < firstColumnIndex;
        }

        public float getColumnsWidth() {
            return columnsWidth;
        }

        /** Row header columns plus this panel's columns. */
        public float getTableWidth() {
            return rowHeaderWidth + columnsWidth;
        }

        public boolean isOnlyPanel() {
            return total == 1;
        }

        public String getCaption() {
            if (isOnlyPanel()) {
                return "";
            }
            int firstBlockNumber = columns.get(0).getColumnLeaf().getLeafIndex() + 1;
            int lastBlockNumber = columns.get(columns.size() - 1).getColumnLeaf().getLeafIndex() + 1;
            String range = firstBlockNumber == lastBlockNumber
                    ? "Column " + firstBlockNumber
                    : "Columns " + firstBlockNumber + "–" + lastBlockNumber;
            return range + " of " + totalBlockCount + " · Part " + (index + 1) + " of " + total;
        }

        @Override
        public String toString() {
            return "panel " + (index + 1) + "/" + total + " " + blocks;
        }
    }
}
