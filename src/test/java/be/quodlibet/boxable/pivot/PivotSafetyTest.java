package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.Test;

import be.quodlibet.boxable.pivot.render.PageSize;
import be.quodlibet.boxable.pivot.render.PivotRenderResult;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.pivot.style.RowGroupScope;

/**
 * Unusual or invalid input fails clearly, or renders something sensible,
 * rather than failing later with an unrelated error or a silent empty PDF.
 */
public class PivotSafetyTest {

    private static PivotSchema schema(Density rowDensity) {
        return PivotSchema.builder()
                .rowField("region", "Region")
                .rowField("country", "Country")
                .columnField("year", "Year")
                .measure(PivotMeasure.of("units", "Units", Aggregation.SUM))
                .rowAxisDensity(rowDensity)
                .build();
    }

    private static PivotRecord record(List<String> rowPath, String year, long units, boolean flagged) {
        Map<String, PivotValue> measures = new HashMap<String, PivotValue>();
        measures.put("units", PivotValue.of(units, Aggregation.SUM));
        Map<String, Boolean> flags = new HashMap<String, Boolean>();
        flags.put("hot", flagged);
        return new PivotRecord(rowPath, Arrays.asList(year), measures, flags, 1, false, false);
    }

    private static String text(PDDocument document) throws IOException {
        return new PDFTextStripper().getText(document);
    }

    // R1: empty data

    @Test
    public void anEmptyModelPrintsTheTitleAndANoDataNotice() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotTable.builder()
                    .model(PivotModel.builder(schema(Density.SPARSE)).build())
                    .pageSize(PageSize.A4, PageSize.Orientation.PORTRAIT)
                    .title("Orders")
                    .build()
                    .renderTo(document);

            assertEquals(1, result.pageCount());
            String text = text(document);
            assertTrue(text, text.contains("Orders"));
            assertTrue(text, text.contains("No data"));
        } finally {
            document.close();
        }
    }

    @Test
    public void anEmptyModelCanStillAddNoPages() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotTable.builder()
                    .model(PivotModel.builder(schema(Density.SPARSE)).build())
                    .noDataMessage(null)
                    .build()
                    .renderTo(document);

            assertEquals(0, result.pageCount());
            assertEquals(0, document.getNumberOfPages());
        } finally {
            document.close();
        }
    }

    // R2: validation

    @Test
    public void aRecordWithTooFewRowLabelsIsRejectedWithItsPosition() {
        PivotModel.Builder model = PivotModel.builder(schema(Density.SPARSE));
        model.record(record(Arrays.asList("EMEA", "France"), "2025", 1, false));
        try {
            model.record(record(Arrays.asList("EMEA"), "2025", 1, false));
            fail("a short row path must be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("#1"));
            assertTrue(expected.getMessage(), expected.getMessage().contains("1 row labels"));
        }
    }

    @Test
    public void aNullLabelIsRejectedWhereItIsMade() {
        try {
            record(Arrays.asList("EMEA", null), "2025", 1, false);
            fail("a null label must be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("position 1"));
        }
    }

    @Test
    public void aRecordKeepsItsOwnCopyOfItsPaths() {
        List<String> rowPath = new ArrayList<String>(Arrays.asList("EMEA", "France"));
        PivotRecord record = record(rowPath, "2025", 1, false);
        rowPath.set(1, "Spain");

        assertEquals(Arrays.asList("EMEA", "France"), record.getRowPath());
    }

    @Test
    public void nullMeasureAndFlagMapsMeanNone() {
        PivotRecord record = new PivotRecord(Arrays.asList("EMEA", "France"), Arrays.asList("2025"), null, null, 0,
                false, false);

        assertTrue(record.getMeasure("units").isNotAvailable());
        assertTrue(record.getPpe().isEmpty());
    }

    @Test(expected = IllegalArgumentException.class)
    public void aFieldIdUsedOnBothAxesIsRejected() {
        PivotSchema.builder().rowField("year", "Year").columnField("year", "Year")
                .measure(PivotMeasure.of("units", "Units", Aggregation.SUM)).build();
    }

    @Test(expected = IllegalArgumentException.class)
    public void aRepeatedMeasureIdIsRejected() {
        PivotSchema.builder().rowField("region", "Region").columnField("year", "Year")
                .measure(PivotMeasure.of("units", "Units", Aggregation.SUM))
                .measure(PivotMeasure.of("units", "Units again", Aggregation.SUM)).build();
    }

    @Test(expected = IllegalArgumentException.class)
    public void aNonPositiveMeasureWidthIsRejected() {
        PivotMeasure.of("units", "Units", Aggregation.SUM).width(0f);
    }

    // R3: duplicates

    /**
     * Two records for one intersection: the later one wins everywhere, so a
     * group is not colored by a flag on a record that is never shown.
     */
    @Test
    public void aLaterDuplicateReplacesTheEarlierOneForValueAndFlags() throws IOException {
        PivotModel model = PivotModel.builder(schema(Density.SPARSE))
                .record(record(Arrays.asList("EMEA", "France"), "2025", 111, true))
                .record(record(Arrays.asList("APAC", "Japan"), "2025", 5, false))
                .record(record(Arrays.asList("EMEA", "France"), "2025", 222, false))
                .build();

        assertEquals(1, model.getDuplicateRecordCount());
        assertEquals(2, model.getDataRecords().size());

        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotTable.builder()
                    .model(model)
                    .pageSize(PageSize.A4, PageSize.Orientation.PORTRAIT)
                    .rowGroupRule("region", "hot", PivotStyle.create().fillColor(java.awt.Color.RED),
                            RowGroupScope.LABEL)
                    .build()
                    .renderTo(document);

            String text = text(document);
            assertTrue(text, text.contains("222"));
            assertTrue(text, !text.contains("111"));
            assertNull(result.layout().recordAt(Arrays.asList("EMEA", "France"), Arrays.asList("2024")));
        } finally {
            document.close();
        }
    }

    // R4: strict pagination

    @Test
    public void strictPaginationThrowsWhereLenientModeOnlyCounts() throws IOException {
        PivotModel model = PivotModel.builder(schema(Density.SPARSE))
                .record(record(Arrays.asList("EMEA", "France"), "2025", 123456789, false))
                .record(record(Arrays.asList("EMEA", "Spain"), "2025", 123456789, true))
                .record(record(Arrays.asList("EMEA", "Italy"), "2025", 123456789, false))
                .build();
        PivotTable.Builder builder = PivotTable.builder()
                .model(model)
                .pageSize(new PDRectangle(300f, 200f))
                .margin(10f)
                .ppeRule("hot", PivotStyle.create().fontSize(60f));

        PDDocument lenient = new PDDocument();
        try {
            assertTrue(builder.build().renderTo(lenient).unplannedPageBreaks() > 0);
        } finally {
            lenient.close();
        }

        PDDocument strict = new PDDocument();
        try {
            builder.strictPagination(true).build().renderTo(strict);
            fail("strict mode must refuse an unplanned break");
        } catch (PivotPaginationException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("taller than a whole page"));
        } finally {
            strict.close();
        }
    }

    // R6: only "too wide" is retried at a smaller font

    @Test
    public void aFormatterFailureIsNotRetriedAsTooWide() throws IOException {
        final int[] calls = { 0 };
        PivotSchema schema = PivotSchema.builder()
                .rowField("region", "Region")
                .rowField("country", "Country")
                .columnField("year", "Year")
                .measure(PivotMeasure.of("units", "Units", Aggregation.SUM).format(new ValueFormatter() {
                    @Override
                    public String format(Object value) {
                        calls[0]++;
                        throw new IllegalStateException("formatter is broken");
                    }
                }))
                .build();
        PivotModel model = PivotModel.builder(schema)
                .record(record(Arrays.asList("EMEA", "France"), "2025", 1, false))
                .build();

        PDDocument document = new PDDocument();
        try {
            PivotTable.builder().model(model).build().renderTo(document);
            fail("the formatter's failure must surface");
        } catch (IllegalStateException expected) {
            assertEquals("formatter is broken", expected.getMessage());
            assertEquals("tried once, not once per shrink step", 1, calls[0]);
        } finally {
            document.close();
        }
    }

    @Test
    public void aPivotTooWideForAnyFontRaisesTheDedicatedException() throws IOException {
        PivotModel model = PivotModel.builder(schema(Density.SPARSE))
                .record(record(Arrays.asList("EMEA", "France"), "2025", 1, false))
                .build();
        PDDocument document = new PDDocument();
        try {
            PivotTable.builder().model(model).pageSize(new PDRectangle(60f, 400f)).margin(5f).build()
                    .renderTo(document);
            fail("a 50pt page cannot hold the row headers");
        } catch (PivotTooWideException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("row header columns"));
        } finally {
            document.close();
        }
    }

    // P5: dense axis cap

    /** 3 levels x 200 values, dense, would be 8 million rows: refused before it is built. */
    @Test(timeout = 20000)
    public void aDenseAxisThatWouldMultiplyIntoMillionsOfRowsIsRefusedUpFront() throws IOException {
        PivotSchema schema = PivotSchema.builder()
                .rowField("a", "A").rowField("b", "B").rowField("c", "C")
                .columnField("year", "Year")
                .measure(PivotMeasure.of("units", "Units", Aggregation.SUM))
                .rowAxisDensity(Density.DENSE)
                .build();
        PivotModel.Builder model = PivotModel.builder(schema);
        for (int i = 0; i < 200; i++) {
            String v = "v" + i;
            model.record(new PivotRecord(Arrays.asList(v, v, v), Arrays.asList("2025"),
                    Collections.<String, PivotValue> emptyMap(), null, 1, false, false));
        }

        PDDocument document = new PDDocument();
        try {
            PivotTable.builder().model(model.build()).build().renderTo(document);
            fail("8 million dense rows must be refused");
        } catch (PivotLimitException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("8,000,000"));
            assertTrue(expected.getMessage(), expected.getMessage().contains("maxAxisLeaves"));
        } finally {
            document.close();
        }
    }

    @Test
    public void theAxisLimitCanBeLowered() throws IOException {
        PivotModel model = PivotModel.builder(schema(Density.SPARSE))
                .record(record(Arrays.asList("EMEA", "France"), "2025", 1, false))
                .record(record(Arrays.asList("EMEA", "Spain"), "2025", 1, false))
                .record(record(Arrays.asList("EMEA", "Italy"), "2025", 1, false))
                .build();
        PDDocument document = new PDDocument();
        try {
            PivotTable.builder().model(model).maxAxisLeaves(2).build().renderTo(document);
            fail("3 rows exceed a limit of 2");
        } catch (PivotLimitException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("3 distinct paths"));
        } finally {
            document.close();
        }
    }
}
