package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import be.quodlibet.boxable.pivot.layout.AxisNode;
import be.quodlibet.boxable.pivot.layout.ColumnMetrics;
import be.quodlibet.boxable.pivot.layout.ColumnModel;
import be.quodlibet.boxable.pivot.layout.PivotAxis;

public class ColumnModelTest {

    private static final float TOLERANCE = 0.001f;

    private static final List<PivotField> COLUMN_FIELDS = Arrays.asList(
            PivotField.of("product", "Product"),
            PivotField.of("salesperson", "Salesperson"),
            PivotField.of("order_id", "Order"));

    private static final List<PivotMeasure> MEASURES = Arrays.asList(
            PivotMeasure.of("units_sold", "Units", Aggregation.SUM).width(55f),
            PivotMeasure.of("unit_price", "Price", Aggregation.SUM).width(55f),
            PivotMeasure.of("total_revenue", "Revenue", Aggregation.SUM).width(55f));

    /** Fixed widths, so the arithmetic under test is the layout's and not a font's. */
    private static class FixedMetrics implements ColumnMetrics {

        private final float labelWidth;
        private final float headerMinWidth;
        private final float maxColumnWidth;

        FixedMetrics(float labelWidth) {
            this(labelWidth, labelWidth, Float.MAX_VALUE / 4f);
        }

        FixedMetrics(float labelWidth, float headerMinWidth, float maxColumnWidth) {
            this.labelWidth = labelWidth;
            this.headerMinWidth = headerMinWidth;
            this.maxColumnWidth = maxColumnWidth;
        }

        @Override
        public float leafWidth(AxisNode columnLeaf, PivotMeasure measure) {
            return measure.getPreferredWidth();
        }

        @Override
        public float headerLabelWidth(String label, int level) {
            return labelWidth;
        }

        @Override
        public float headerMinWidth(String label, int level) {
            return headerMinWidth;
        }

        @Override
        public float maxColumnWidth() {
            return maxColumnWidth;
        }
    }

    private static Set<List<String>> columnPaths() {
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
        return paths;
    }

    private static ColumnModel build(ColumnMetrics metrics) {
        PivotAxis axis = PivotAxis.build(COLUMN_FIELDS, columnPaths(), Density.SPARSE);
        return ColumnModel.build(axis, MEASURES, metrics);
    }

    @Test
    public void producesOneColumnPerLeafAndMeasure() {
        ColumnModel model = build(new FixedMetrics(10f));

        assertEquals(30, model.getLeafColumns().size());
        assertEquals(10, model.getBlocks().size());
        assertEquals("three axis levels plus the measure labels", 4, model.getHeaderLevelCount());
    }

    @Test
    public void everyHeaderCellWidthIsTheSumOfTheLeafWidthsItSpans() {
        ColumnModel model = build(new FixedMetrics(10f));

        for (List<ColumnModel.HeaderCell> level : model.getHeaderLevels()) {
            for (ColumnModel.HeaderCell cell : level) {
                float spanned = 0f;
                for (ColumnModel.LeafColumn column : cell.getSpannedColumns()) {
                    spanned += column.getWidth();
                }
                assertEquals("header '" + cell.getLabel() + "' at level " + cell.getLevel(),
                        spanned, cell.getWidth(), TOLERANCE);
            }
        }
    }

    @Test
    public void everyHeaderLevelSpansTheFullTableWidth() {
        ColumnModel model = build(new FixedMetrics(10f));

        for (List<ColumnModel.HeaderCell> level : model.getHeaderLevels()) {
            float total = 0f;
            for (ColumnModel.HeaderCell cell : level) {
                total += cell.getWidth();
            }
            assertEquals("level must reconcile with the leaf row",
                    model.getTotalWidth(), total, TOLERANCE);
        }
    }

    @Test
    public void theInvariantSurvivesLabelsWiderThanTheirSpan() {
        // 400pt labels far exceed a 3 x 55pt block, forcing the shortfall to be
        // spread across the leaves at every level.
        ColumnModel model = build(new FixedMetrics(400f));

        for (List<ColumnModel.HeaderCell> level : model.getHeaderLevels()) {
            float total = 0f;
            for (ColumnModel.HeaderCell cell : level) {
                float spanned = 0f;
                for (ColumnModel.LeafColumn column : cell.getSpannedColumns()) {
                    spanned += column.getWidth();
                }
                assertEquals(spanned, cell.getWidth(), TOLERANCE);
                total += cell.getWidth();
            }
            assertEquals(model.getTotalWidth(), total, TOLERANCE);
        }
    }

    @Test
    public void aWideLabelWidensTheColumnsBeneathIt() {
        ColumnModel narrow = build(new FixedMetrics(10f));
        ColumnModel wide = build(new FixedMetrics(400f));

        assertTrue("wide labels must grow the table", wide.getTotalWidth() > narrow.getTotalWidth());
    }

    @Test
    public void blocksKeepAllMeasuresOfOneColumnLeafTogether() {
        ColumnModel model = build(new FixedMetrics(10f));

        for (ColumnModel.ColumnBlock block : model.getBlocks()) {
            assertEquals(MEASURES.size(), block.getColumns().size());
            for (ColumnModel.LeafColumn column : block.getColumns()) {
                assertEquals(block.getLeaf(), column.getColumnLeaf());
            }
        }
    }

    @Test
    public void blockWidthsSumToTheTableWidth() {
        ColumnModel model = build(new FixedMetrics(10f));

        float total = 0f;
        for (ColumnModel.ColumnBlock block : model.getBlocks()) {
            total += block.getWidth();
        }
        assertEquals(model.getTotalWidth(), total, TOLERANCE);
    }

    @Test
    public void aShortHeaderWidensExactlyAsBefore() {
        // 10pt is far under 3 x 50pt, so the max width never enters into it,
        // and the label never exceeds the leaf's own preferred width anyway.
        ColumnModel model = build(new FixedMetrics(10f, 10f, 50f));

        for (ColumnModel.LeafColumn column : model.getLeafColumns()) {
            assertEquals(55f, column.getWidth(), TOLERANCE);
        }
    }

    @Test
    public void aHeaderWiderThanTheMaxColumnWidthWrapsInsteadOfGrowingWithoutLimit() {
        // A 400pt single-line label would normally spread across a 3 x 55pt
        // block, but a 50pt max column width means one line would need more
        // than 3 x 50pt, so widening stops at the 90pt widest-word floor
        // instead, well short of 400, and the header wraps the rest.
        ColumnModel unlimited = build(new FixedMetrics(400f, 90f, Float.MAX_VALUE / 4f));
        ColumnModel capped = build(new FixedMetrics(400f, 90f, 50f));

        assertTrue("an unlimited max still spreads the full label width",
                unlimited.getTotalWidth() > capped.getTotalWidth());

        for (ColumnModel.LeafColumn column : capped.getLeafColumns()) {
            assertEquals("widening stops at the widest-word floor, not the full label",
                    90f, column.getWidth(), TOLERANCE);
        }
    }
}
