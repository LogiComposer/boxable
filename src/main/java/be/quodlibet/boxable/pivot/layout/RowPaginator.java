package be.quodlibet.boxable.pivot.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Plans which body rows go on which page.
 * Boxable does not repeat row labels after its own page breaks, so breaks are planned here.
 */
public final class RowPaginator {

    /** Spare space per page so rounding never triggers a Boxable break. */
    public static final float SLACK = 1f;

    private RowPaginator() {
    }

    /**
     * @param firstHeights row heights when a row opens a page, with reprinted labels
     * @param firstSpace space left on the current page; zero or less means start a new page
     * @param minRowsOnFirstPage start a new page if fewer rows than this fit on the current one
     */
    public static Plan plan(float[] heights, float[] firstHeights, boolean lastIsTotal, float firstSpace,
            float fullSpace, int minRowsOnFirstPage, float nominalRowHeight) {
        if (heights.length != firstHeights.length) {
            throw new IllegalArgumentException("heights and firstHeights must have the same length");
        }
        if (heights.length == 0) {
            return new Plan(false, Collections.<Block> emptyList());
        }
        boolean newPage = !roomFor(heights, firstHeights, firstSpace, minRowsOnFirstPage, nominalRowHeight);

        List<Block> blocks = new ArrayList<Block>();
        float space = newPage ? fullSpace : firstSpace;
        int start = 0;
        float used = firstHeights[0];
        for (int i = 1; i < heights.length; i++) {
            if (used + heights[i] > space - SLACK) {
                blocks.add(new Block(start, i));
                start = i;
                used = firstHeights[i];
                space = fullSpace;
            } else {
                used += heights[i];
            }
        }
        blocks.add(new Block(start, heights.length));

        keepTotalRowCompany(blocks, lastIsTotal, heights, firstHeights, fullSpace);
        return new Plan(newPage, blocks);
    }

    private static boolean roomFor(float[] heights, float[] firstHeights, float space, int minRows,
            float nominalRowHeight) {
        if (space <= 0f) {
            return false;
        }
        float required = 0f;
        for (int i = 0; i < Math.max(1, minRows); i++) {
            if (i < heights.length) {
                required += i == 0 ? firstHeights[0] : heights[i];
            } else {
                required += nominalRowHeight;
            }
        }
        return required <= space - SLACK;
    }

    /** Moves one data row onto a last page that holds only the total row, if it fits. */
    private static void keepTotalRowCompany(List<Block> blocks, boolean lastIsTotal, float[] heights,
            float[] firstHeights, float fullSpace) {
        int n = blocks.size();
        if (!lastIsTotal || n < 2) {
            return;
        }
        Block last = blocks.get(n - 1);
        Block previous = blocks.get(n - 2);
        int moved = previous.end - 1;
        if (last.size() == 1 && previous.size() > 1
                && firstHeights[moved] + heights[last.start] <= fullSpace - SLACK) {
            blocks.set(n - 2, new Block(previous.start, previous.end - 1));
            blocks.set(n - 1, new Block(last.start - 1, last.end));
        }
    }

    /** The planned blocks and whether the first starts on a new page. */
    public static final class Plan {

        private final boolean startsOnNewPage;
        private final List<Block> blocks;

        Plan(boolean startsOnNewPage, List<Block> blocks) {
            this.startsOnNewPage = startsOnNewPage;
            this.blocks = Collections.unmodifiableList(blocks);
        }

        public boolean startsOnNewPage() {
            return startsOnNewPage;
        }

        public List<Block> getBlocks() {
            return blocks;
        }
    }

    /** One page's rows, from start inclusive to end exclusive. */
    public static final class Block {

        private final int start;
        private final int end;

        public Block(int start, int end) {
            this.start = start;
            this.end = end;
        }

        public int getStart() {
            return start;
        }

        public int getEnd() {
            return end;
        }

        public int size() {
            return end - start;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Block && ((Block) other).start == start && ((Block) other).end == end;
        }

        @Override
        public int hashCode() {
            return 31 * start + end;
        }

        @Override
        public String toString() {
            return "[" + start + ", " + end + ")";
        }
    }
}
