package be.quodlibet.boxable.pivot.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Cuts a pivot's body rows into page-sized blocks, so that the renderer can
 * draw one table per page and knows which row opens each page.
 * <p>
 * Boxable breaks a long table by itself, but it only repeats header rows on
 * the new page, never the row group labels that were printed further up the
 * previous one, so a page could start with its Region and Country blank.
 * Planning the breaks here instead lets the first row of every page reprint
 * its labels. Each block is sized to fit with {@link #SLACK} to spare, so
 * Boxable never needs to break a planned table itself.
 * <p>
 * Pure arithmetic over measured heights: no PDFBox, so it is unit tested
 * directly.
 */
public final class RowPaginator {

    /** Kept free below the last row of a block, so rounding never tips Boxable into a break. */
    public static final float SLACK = 1f;

    private RowPaginator() {
    }

    /**
     * @param heights
     *            height of each body row as drawn mid-page
     * @param firstHeights
     *            height of each body row when it opens a page; at least
     *            {@code heights[i]}, and taller when its reprinted labels wrap
     * @param lastIsTotal
     *            whether the last row is the total row, which is never left
     *            alone on a page
     * @param firstSpace
     *            body space left on the current page, below the table's
     *            header; zero or less when the table cannot start there
     * @param fullSpace
     *            body space on a fresh page, below the table's header
     * @param minRowsOnFirstPage
     *            the table starts on a fresh page rather than open with fewer
     *            than this many rows on the current one; rows the table does
     *            not have count at {@code nominalRowHeight}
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

    /**
     * A last page holding nothing but the total row takes one data row from
     * the page before, provided the two fit a page together; otherwise the
     * total stays alone rather than overfill its page.
     */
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

    /** The planned blocks, and whether the first one starts on a fresh page. */
    public static final class Plan {

        private final boolean startsOnNewPage;
        private final List<Block> blocks;

        Plan(boolean startsOnNewPage, List<Block> blocks) {
            this.startsOnNewPage = startsOnNewPage;
            this.blocks = Collections.unmodifiableList(blocks);
        }

        /** True when the first block could not open on the current page. */
        public boolean startsOnNewPage() {
            return startsOnNewPage;
        }

        public List<Block> getBlocks() {
            return blocks;
        }
    }

    /** One page's rows: indices {@code [start, end)} into the body rows. */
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
