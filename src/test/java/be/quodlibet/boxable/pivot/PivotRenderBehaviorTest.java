package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.Test;

import be.quodlibet.boxable.pivot.render.PivotRenderOptions;
import be.quodlibet.boxable.pivot.render.PivotRenderResult;
import be.quodlibet.boxable.pivot.render.PivotTableRenderer;

/** Tests panel page sharing, font shrinking and wide-pivot speed. */
public class PivotRenderBehaviorTest {

    private static PivotSchema basicSchema() {
        return PivotSchema.builder()
                .rowField("row", "Row")
                .columnField("col", "Column")
                .measure(PivotMeasure.of("value", "Value", Aggregation.SUM).width(40f))
                .rowAxisDensity(Density.SPARSE)
                .columnAxisDensity(Density.SPARSE)
                .build();
    }

    private static PivotModel modelOf(PivotSchema schema, int rowCount, int columnCount) {
        PivotModel.Builder builder = PivotModel.builder(schema);
        for (int r = 0; r < rowCount; r++) {
            for (int c = 0; c < columnCount; c++) {
                Map<String, PivotValue> measures = new HashMap<String, PivotValue>();
                measures.put("value", PivotValue.of(r * 1000 + c, Aggregation.SUM));
                builder.record(new PivotRecord(java.util.Arrays.asList("Row " + r),
                        java.util.Arrays.asList("Col " + c), measures, new HashMap<String, Boolean>(), 1,
                        false, false));
            }
        }
        return builder.build();
    }

    @Test
    public void continuationPanelsShareAPageWhenThereIsRoom() throws IOException {
        PivotSchema schema = basicSchema();
        PivotModel model = modelOf(schema, 2, 40);

        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotTable.builder()
                    .model(model)
                    .pageSize(new PDRectangle(600f, 700f))
                    .margin(10f)
                    .build()
                    .renderTo(document);

            assertTrue("this width must force more than one panel", result.panelCount() > 1);
            assertTrue("panels with only two rows each must share pages",
                    result.pageCount() < result.panelCount());
        } finally {
            document.close();
        }
    }

    /** An unreachable minBodyRowsBeforeBreak forces one page per panel. */
    @Test
    public void aContinuationPanelMovesToANewPageWithoutEnoughRoom() throws IOException {
        PivotSchema schema = basicSchema();
        PivotModel model = modelOf(schema, 2, 40);

        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotTable.builder()
                    .model(model)
                    .pageSize(new PDRectangle(600f, 700f))
                    .margin(10f)
                    .minBodyRowsBeforeBreak(10000)
                    .build()
                    .renderTo(document);

            assertTrue("this width must force more than one panel", result.panelCount() > 1);
            assertEquals("an impossible row requirement forces one page per panel",
                    result.panelCount(), result.pageCount());
        } finally {
            document.close();
        }
    }

    /** One block whose width comes from text only, so it scales with the font. */
    private static PivotRenderOptions shrinkableSingleBlockOptions() {
        PivotSchema schema = PivotSchema.builder()
                .rowField("row", "Row")
                .columnField("col", "Column")
                .measure(PivotMeasure.of("value", "Value", Aggregation.SUM).width(1f))
                .rowAxisDensity(Density.SPARSE)
                .columnAxisDensity(Density.SPARSE)
                .build();

        Map<String, PivotValue> measures = new HashMap<String, PivotValue>();
        measures.put("value", PivotValue.of(123456789L, Aggregation.SUM));
        PivotModel model = PivotModel.builder(schema)
                .record(new PivotRecord(java.util.Arrays.asList("Row 0000000000"),
                        java.util.Arrays.asList("Col 0000000000"), measures, new HashMap<String, Boolean>(),
                        1, false, false))
                .build();

        return new PivotRenderOptions().model(model).minColumnWidth(0f).maxColumnWidth(Float.MAX_VALUE / 4f)
                .minRowHeaderWidth(0f);
    }

    @Test
    public void aColumnThatDoesNotFitAtFullSizeShrinksInsteadOfFailing() throws IOException {
        float margin = 10f;
        PivotRenderOptions options = shrinkableSingleBlockOptions();
        float unsplitWidth = new PivotTableRenderer(options).measureUnsplitWidth();
        float printableWidth = unsplitWidth * 0.85f;
        options.pageSize(new PDRectangle(printableWidth + 2 * margin, 400f)).margin(margin);

        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = new PivotTableRenderer(options).render(document);

            assertTrue("a column that is merely a bit too wide should shrink, not fail",
                    result.fontScale() < 1f);
            assertEquals(1, result.panelCount());
        } finally {
            document.close();
        }
    }

    @Test
    public void aColumnFarTooWideStillFailsRatherThanShrinkingIntoIllegibility() throws IOException {
        float margin = 10f;
        PivotRenderOptions options = shrinkableSingleBlockOptions();
        float unsplitWidth = new PivotTableRenderer(options).measureUnsplitWidth();
        float printableWidth = unsplitWidth * 0.5f;
        options.pageSize(new PDRectangle(printableWidth + 2 * margin, 400f)).margin(margin);

        PDDocument document = new PDDocument();
        try {
            new PivotTableRenderer(options).render(document);
            fail("expected the page to still be reported as too narrow");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("pt"));
        } finally {
            document.close();
        }
    }

    /** Guards against quadratic slowdowns; not a precise budget. */
    @Test
    public void aWidePivotWithManyRowsRendersInReasonableTime() throws IOException {
        PivotSchema schema = basicSchema();
        PivotModel model = modelOf(schema, 500, 120);

        PDDocument document = new PDDocument();
        try {
            long start = System.nanoTime();
            PivotRenderResult result = PivotTable.builder()
                    .model(model)
                    .pageSize(new PDRectangle(1600f, 900f))
                    .margin(20f)
                    .build()
                    .renderTo(document);
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

            System.out.println("120 columns x 500 rows: " + result.panelCount() + " panel(s), "
                    + result.pageCount() + " page(s) in " + elapsedMs + "ms");

            assertTrue("120 columns x 500 rows took " + elapsedMs + "ms, which is unexpectedly slow",
                    elapsedMs < 10_000);
        } finally {
            document.close();
        }
    }
}
