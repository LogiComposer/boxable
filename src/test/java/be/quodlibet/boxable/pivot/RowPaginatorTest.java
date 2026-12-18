package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import be.quodlibet.boxable.pivot.layout.RowPaginator;
import be.quodlibet.boxable.pivot.layout.RowPaginator.Block;
import be.quodlibet.boxable.pivot.layout.RowPaginator.Plan;

public class RowPaginatorTest {

    private static float[] uniform(int count, float height) {
        float[] heights = new float[count];
        Arrays.fill(heights, height);
        return heights;
    }

    private static List<Block> blocks(Block... blocks) {
        return Arrays.asList(blocks);
    }

    /** 100pt of space holds eight 12pt rows (96pt) with the slack to spare, not nine. */
    @Test
    public void fillsEachPageWithAsManyRowsAsFit() {
        float[] h = uniform(20, 12f);
        Plan plan = RowPaginator.plan(h, h, false, 100f, 100f, 1, 12f);

        assertFalse(plan.startsOnNewPage());
        assertEquals(blocks(new Block(0, 8), new Block(8, 16), new Block(16, 20)), plan.getBlocks());
    }

    @Test
    public void everyRowAppearsInExactlyOneBlockInOrder() {
        float[] h = { 10f, 30f, 12f, 12f, 50f, 12f, 12f, 12f, 40f, 12f };
        Plan plan = RowPaginator.plan(h, h, false, 70f, 90f, 1, 12f);

        int expectedStart = 0;
        for (Block block : plan.getBlocks()) {
            assertEquals(expectedStart, block.getStart());
            assertTrue(block.size() >= 1);
            expectedStart = block.getEnd();
        }
        assertEquals(h.length, expectedStart);
    }

    /** The first page may have less room than the rest, as when a panel starts mid-page. */
    @Test
    public void theFirstPageCanHoldFewerRowsThanTheRest() {
        float[] h = uniform(12, 10f);
        Plan plan = RowPaginator.plan(h, h, false, 45f, 100f, 1, 10f);

        assertEquals(blocks(new Block(0, 4), new Block(4, 12)), plan.getBlocks());
    }

    /** A row that opens a page counts at its opening height, where reprinted labels may wrap. */
    @Test
    public void aRowOpeningAPageCountsAtItsOpeningHeight() {
        float[] h = uniform(10, 10f);
        float[] first = uniform(10, 25f);
        Plan plan = RowPaginator.plan(h, first, false, 60f, 60f, 1, 10f);

        // 25 + 10 + 10 = 45 fits in 59; one more row would make 55, still fits; 65 does not.
        assertEquals(new Block(0, 4), plan.getBlocks().get(0));
        assertEquals(new Block(4, 8), plan.getBlocks().get(1));
    }

    @Test
    public void tooLittleRoomForTheMinimumRowsStartsOnANewPage() {
        float[] h = uniform(10, 12f);
        Plan plan = RowPaginator.plan(h, h, false, 30f, 100f, 3, 12f);

        assertTrue("3 rows need 36pt but only 30pt is left", plan.startsOnNewPage());
        assertEquals(new Block(0, 8), plan.getBlocks().get(0));
    }

    @Test
    public void noRoomAtAllStartsOnANewPage() {
        float[] h = uniform(3, 12f);
        assertTrue(RowPaginator.plan(h, h, false, 0f, 100f, 1, 12f).startsOnNewPage());
    }

    /** Rows the table does not have still count at nominal height, as the minimum always has. */
    @Test
    public void missingRowsCountAtNominalHeightForTheMinimum() {
        float[] h = uniform(2, 12f);
        assertTrue(RowPaginator.plan(h, h, false, 50f, 500f, 10, 12f).startsOnNewPage());
        assertFalse(RowPaginator.plan(h, h, false, 50f, 500f, 2, 12f).startsOnNewPage());
    }

    @Test
    public void theTotalRowIsNeverLeftAloneOnAPage() {
        float[] h = uniform(9, 12f);
        Plan plan = RowPaginator.plan(h, h, true, 100f, 100f, 1, 12f);

        assertEquals("the last data row moves over to keep the total company",
                blocks(new Block(0, 7), new Block(7, 9)), plan.getBlocks());
    }

    @Test
    public void aRowTallerThanAPageGetsAPageOfItsOwn() {
        float[] h = { 12f, 500f, 12f };
        Plan plan = RowPaginator.plan(h, h, false, 100f, 100f, 1, 12f);

        assertEquals(blocks(new Block(0, 1), new Block(1, 2), new Block(2, 3)), plan.getBlocks());
    }

    @Test
    public void noRowsMeansNoBlocks() {
        assertTrue(RowPaginator.plan(new float[0], new float[0], false, 100f, 100f, 1, 12f).getBlocks().isEmpty());
    }

    /**
     * The total row would be alone on the last page, but the row that could
     * join it is much taller as the first row of a page (its labels are
     * reprinted there): moving it would overfill the page, so the total stays
     * alone.
     */
    @Test
    public void theTotalRowStaysAloneRatherThanOverfillItsPage() {
        float[] h = uniform(9, 12f);
        float[] first = uniform(9, 12f);
        first[7] = 90f;
        Plan plan = RowPaginator.plan(h, first, true, 100f, 100f, 1, 12f);

        assertEquals(blocks(new Block(0, 8), new Block(8, 9)), plan.getBlocks());
    }
}
