package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import be.quodlibet.boxable.pivot.layout.AxisNode;
import be.quodlibet.boxable.pivot.layout.ColumnMetrics;
import be.quodlibet.boxable.pivot.layout.ColumnModel;
import be.quodlibet.boxable.pivot.layout.PanelSplitter;
import be.quodlibet.boxable.pivot.layout.PivotAxis;

public class PanelSplitterTest {

    private static final float ROW_HEADER_WIDTH = 180f;

    private static final List<PivotField> COLUMN_FIELDS = Arrays.asList(
            PivotField.of("product", "Product"),
            PivotField.of("salesperson", "Salesperson"),
            PivotField.of("order_id", "Order"));

    /** Five 55pt measures, so every block is exactly 275pt. */
    private static final List<PivotMeasure> MEASURES = Arrays.asList(
            PivotMeasure.of("units_sold", "Units", Aggregation.SUM).width(55f),
            PivotMeasure.of("unit_price", "Price", Aggregation.SUM).width(55f),
            PivotMeasure.of("total_revenue", "Revenue", Aggregation.SUM).width(55f),
            PivotMeasure.of("calc_volume", "Volume", Aggregation.CALC).width(55f),
            PivotMeasure.of("status", "Count", Aggregation.COUNT).width(55f));

    private static final ColumnMetrics FIXED = new ColumnMetrics() {
        @Override
        public float leafWidth(AxisNode columnLeaf, PivotMeasure measure) {
            return measure.getPreferredWidth();
        }

        @Override
        public float headerLabelWidth(String label, int level) {
            return 0f;
        }

        @Override
        public float headerMinWidth(String label, int level) {
            return 0f;
        }

        @Override
        public float maxColumnWidth() {
            return Float.MAX_VALUE / 4f;
        }
    };

    private static ColumnModel tenBlocks() {
        Set<List<String>> paths = new LinkedHashSet<List<String>>();
        paths.add(Arrays.asList("Laptops", "Sarah", "ORD-1010"));
        paths.add(Arrays.asList("Laptops", "Marcus", "ORD-1004"));
        paths.add(Arrays.asList("Laptops", "Sarah", "ORD-1001"));
        paths.add(Arrays.asList("Laptops", "Marcus", "ORD-1008"));
        paths.add(Arrays.asList("Monitors", "Sarah", "ORD-1005"));
        paths.add(Arrays.asList("Accessories", "Elena", "ORD-1009"));
        paths.add(Arrays.asList("Accessories", "Elena", "ORD-1006"));
        paths.add(Arrays.asList("Monitors", "Sarah", "ORD-1007"));
        paths.add(Arrays.asList("Monitors", "Marcus", "ORD-1002"));
        paths.add(Arrays.asList("Accessories", "Elena", "ORD-1003"));
        return ColumnModel.build(PivotAxis.build(COLUMN_FIELDS, paths, Density.SPARSE), MEASURES, FIXED);
    }

    private static int panelCount(float printableWidth) {
        return PanelSplitter.split(tenBlocks(), ROW_HEADER_WIDTH, printableWidth).size();
    }

    @Test
    public void tenBlocksOfTwoHundredSeventyFivePoints() {
        ColumnModel columns = tenBlocks();

        assertEquals(10, columns.getBlocks().size());
        assertEquals(275f, columns.getBlocks().get(0).getWidth(), 0.001f);
        assertEquals(2750f, columns.getTotalWidth(), 0.001f);
    }

    /**
     * Counts reflect packing whole top-level product groups where they fit,
     * only splitting a group into its salesperson/order children when the
     * group cannot share a panel with anything else. That trades some of the
     * old flat packing's density for groups that stay together, so a few
     * widths now need one extra panel; see the class comment on
     * {@link PanelSplitter}.
     */
    @Test
    public void panelCountsMatchThePlannedPageSizes() {
        assertEquals("A0 landscape", 1, panelCount(3330f));
        assertEquals("A1 landscape", 2, panelCount(2344f));
        assertEquals("A2 landscape", 3, panelCount(1644f));
        assertEquals("Tabloid landscape", 4, panelCount(1184f));
        assertEquals("A3 landscape", 4, panelCount(1151f));
        assertEquals("Legal landscape", 6, panelCount(968f));
        assertEquals("A4 landscape", 6, panelCount(802f));
        assertEquals("A4 portrait, the lower bound", 10, panelCount(555f));
    }

    @Test
    public void everyPanelFitsThePrintableWidth() {
        for (PanelSplitter.Panel panel : PanelSplitter.split(tenBlocks(), ROW_HEADER_WIDTH, 1184f)) {
            assertTrue(panel + " overflows", panel.getTableWidth() <= 1184f);
        }
    }

    @Test
    public void everyColumnAppearsExactlyOnceAcrossThePanels() {
        ColumnModel columns = tenBlocks();
        List<ColumnModel.LeafColumn> seen = new ArrayList<ColumnModel.LeafColumn>();
        for (PanelSplitter.Panel panel : PanelSplitter.split(columns, ROW_HEADER_WIDTH, 968f)) {
            seen.addAll(panel.getColumns());
        }

        assertEquals(columns.getLeafColumns(), seen);
    }

    @Test
    public void aBlockThatFitsAPanelIsNeverSplitAcrossPanels() {
        for (PanelSplitter.Panel panel : PanelSplitter.split(tenBlocks(), ROW_HEADER_WIDTH, 968f)) {
            for (ColumnModel.ColumnBlock block : panel.getBlocks()) {
                assertTrue("all measures of " + block + " must stay together",
                        panel.getColumns().containsAll(block.getColumns()));
            }
        }
    }

    @Test
    public void everyPanelCarriesTheRowHeaderWidth() {
        for (PanelSplitter.Panel panel : PanelSplitter.split(tenBlocks(), ROW_HEADER_WIDTH, 1184f)) {
            assertEquals(ROW_HEADER_WIDTH, panel.getTableWidth() - panel.getColumnsWidth(), 0.001f);
        }
    }

    @Test
    public void panelsKnowTheirPositionInTheSequence() {
        List<PanelSplitter.Panel> panels = PanelSplitter.split(tenBlocks(), ROW_HEADER_WIDTH, 968f);

        assertEquals(6, panels.size());
        for (int i = 0; i < panels.size(); i++) {
            assertEquals(i, panels.get(i).getIndex());
            assertEquals(6, panels.get(i).getTotal());
        }
        assertEquals("Columns 1–2 of 10 · Part 1 of 6", panels.get(0).getCaption());
    }

    @Test
    public void theSinglePanelCaseNeedsNoCaption() {
        List<PanelSplitter.Panel> panels = PanelSplitter.split(tenBlocks(), ROW_HEADER_WIDTH, 3330f);

        assertEquals(1, panels.size());
        assertTrue(panels.get(0).isOnlyPanel());
        assertEquals("", panels.get(0).getCaption());
    }

    /**
     * 300pt leaves 120pt after the row headers, less than one 275pt block, as
     * on a narrow portrait page. The block's measures are divided across
     * consecutive panels, two 55pt measures at a time, rather than failing.
     */
    @Test
    public void aBlockWiderThanAPanelHasItsMeasuresSplitAcrossPanels() {
        ColumnModel columns = tenBlocks();
        List<PanelSplitter.Panel> panels = PanelSplitter.split(columns, ROW_HEADER_WIDTH, 300f);

        assertEquals("each 5-measure block needs 3 panels of at most 2 measures", 30, panels.size());
        List<ColumnModel.LeafColumn> seen = new ArrayList<ColumnModel.LeafColumn>();
        for (PanelSplitter.Panel panel : panels) {
            assertTrue(panel + " overflows", panel.getTableWidth() <= 300f);
            assertEquals("a panel carries a share of one leaf only", 1, panel.getBlocks().size());
            seen.addAll(panel.getColumns());
        }
        assertEquals(columns.getLeafColumns(), seen);
        assertEquals("Column 1 of 10 · Part 1 of 30", panels.get(0).getCaption());
        assertEquals("Column 1 of 10 · Part 2 of 30", panels.get(1).getCaption());
    }

    @Test
    public void aSingleMeasureTooWideForAnyPageIsReportedByName() {
        try {
            PanelSplitter.split(tenBlocks(), ROW_HEADER_WIDTH, 220f);
            fail("expected a measure column wider than the panel to be rejected rather than clipped");
        } catch (IllegalStateException expected) {
            assertTrue("message should name the column: " + expected.getMessage(),
                    expected.getMessage().contains("ORD-") && expected.getMessage().contains("Units"));
        }
    }

    @Test
    public void rowHeadersWiderThanThePageAreReported() {
        try {
            PanelSplitter.split(tenBlocks(), 600f, 500f);
            fail("expected the row headers alone to be reported as too wide");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("row header"));
        }
    }

    /**
     * Laptops has four orders (1100pt), too wide to share a 1004pt-available
     * panel with anything else at this width, so it must be split into its
     * two salesperson children (550pt each) rather than kept whole.
     */
    @Test
    public void aTopLevelGroupTooWideIsSplitIntoItsChildren() {
        List<PanelSplitter.Panel> panels = PanelSplitter.split(tenBlocks(), ROW_HEADER_WIDTH, 1184f);

        Set<Integer> panelsCarryingLaptops = new LinkedHashSet<Integer>();
        for (PanelSplitter.Panel panel : panels) {
            for (ColumnModel.ColumnBlock block : panel.getBlocks()) {
                if ("Laptops".equals(block.getLeaf().getPath().get(0))) {
                    panelsCarryingLaptops.add(panel.getIndex());
                }
            }
        }

        assertEquals("Laptops no longer fits on one panel, so it must be split across two",
                2, panelsCarryingLaptops.size());
    }

    @Test
    public void isContinuationOfDetectsASplitGroup() {
        ColumnModel columns = tenBlocks();
        List<PanelSplitter.Panel> panels = PanelSplitter.split(columns, ROW_HEADER_WIDTH, 1184f);
        ColumnModel.HeaderCell laptops = findHeaderCell(columns, "Laptops");

        PanelSplitter.Panel firstPanelWithLaptops = null;
        PanelSplitter.Panel secondPanelWithLaptops = null;
        for (PanelSplitter.Panel panel : panels) {
            boolean carriesLaptops = false;
            for (ColumnModel.LeafColumn column : laptops.getSpannedColumns()) {
                if (panel.contains(column)) {
                    carriesLaptops = true;
                    break;
                }
            }
            if (carriesLaptops) {
                if (firstPanelWithLaptops == null) {
                    firstPanelWithLaptops = panel;
                } else {
                    secondPanelWithLaptops = panel;
                }
            }
        }

        assertTrue("expected Laptops to span two panels at this width",
                firstPanelWithLaptops != null && secondPanelWithLaptops != null);
        assertTrue("the first panel to carry a group is never its own continuation",
                !firstPanelWithLaptops.isContinuationOf(laptops));
        assertTrue("a later panel carrying the rest of a split group is a continuation",
                secondPanelWithLaptops.isContinuationOf(laptops));
    }

    private static ColumnModel.HeaderCell findHeaderCell(ColumnModel columns, String label) {
        for (ColumnModel.HeaderCell cell : columns.getHeaderLevels().get(0)) {
            if (label.equals(cell.getLabel())) {
                return cell;
            }
        }
        throw new AssertionError("no level-0 header cell named " + label);
    }
}
