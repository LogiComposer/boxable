package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.Test;

import be.quodlibet.boxable.FontStyle;
import be.quodlibet.boxable.pivot.render.PageSize;
import be.quodlibet.boxable.pivot.render.PivotRenderResult;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.pivot.style.PivotThemes;

/**
 * Guards the row measuring that page planning relies on: it must agree with
 * drawing, so that Boxable never breaks a planned page itself, including in
 * the rare columns whose values wrap; and it must stay fast and light for
 * thousands of rows.
 */
public class PivotScaleTest {

    /**
     * A column fixed narrower than its values makes them wrap, so rows grow
     * taller: those columns are measured cell by cell, and pages must still
     * break exactly where planned.
     */
    @Test
    public void wrappingValuesAreMeasuredSoPagesBreakWherePlanned() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotTable.builder()
                    .model(PivotLargeRowsDemoTest.model(Density.SPARSE))
                    .theme(PivotThemes.businessAnalytics())
                    .pageSize(PageSize.A4, PageSize.Orientation.LANDSCAPE)
                    .columnWidth(Arrays.asList("2025", "Q1", "Hardware"), 24f)
                    .ppeRule("high_revenue", PivotStyle.create().fontStyle(FontStyle.BOLD)
                            .fillColor(new Color(214, 240, 214)))
                    .build()
                    .renderTo(document);

            assertEquals("Boxable broke a planned page itself", 0, result.unplannedPageBreaks());
        } finally {
            document.close();
        }
    }

    /**
     * A row taller than a whole page cannot be planned around: here one
     * flagged cell is styled at a size that wraps it digit by digit. Boxable
     * breaks it itself, and that break is reported, not hidden.
     */
    @Test(timeout = 60000)
    public void aRowTallerThanAPageIsReportedAsAnUnplannedBreak() throws IOException {
        PivotSchema schema = PivotSchema.builder()
                .rowField("row", "Row")
                .columnField("col", "Column")
                .measure(PivotMeasure.of("value", "Value", Aggregation.SUM))
                .rowAxisDensity(Density.SPARSE)
                .build();
        PivotModel.Builder model = PivotModel.builder(schema);
        for (String row : Arrays.asList("A", "B", "C")) {
            Map<String, PivotValue> measures = new HashMap<String, PivotValue>();
            measures.put("value", PivotValue.of(123456789, Aggregation.SUM));
            Map<String, Boolean> flags = new HashMap<String, Boolean>();
            flags.put("huge", "B".equals(row));
            model.record(new PivotRecord(Arrays.asList(row), Arrays.asList("X"), measures, flags, 1, false, false));
        }

        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotTable.builder()
                    .model(model.build())
                    .pageSize(new PDRectangle(300f, 200f))
                    .margin(10f)
                    .ppeRule("huge", PivotStyle.create().fontSize(60f))
                    .build()
                    .renderTo(document);

            assertTrue("and its overflow is reported", result.unplannedPageBreaks() > 0);
        } finally {
            document.close();
        }
    }

    /**
     * Not a precise budget: a guard against measuring regressing to building
     * every row of every panel. 5,000 rows across 8 panels took about 6s
     * before; this allows generous headroom on a slow machine.
     */
    @Test
    public void fiveThousandRowsAcrossEightPanelsRenderPromptly() throws IOException {
        PivotModel model = largeModel(10, 10, 10);
        PDDocument document = new PDDocument();
        try {
            long start = System.nanoTime();
            PivotRenderResult result = PivotTable.builder()
                    .model(model)
                    .pageSize(PageSize.A4, PageSize.Orientation.LANDSCAPE)
                    .build()
                    .renderTo(document);
            long elapsedMs = (System.nanoTime() - start) / 1000000L;
            System.out.println("5,000 rows x 48 columns: " + result.panelCount() + " panels, " + result.pageCount()
                    + " pages in " + elapsedMs + "ms");

            assertEquals(5000, result.layout().getRowAxis().getLeafCount());
            assertEquals(0, result.unplannedPageBreaks());
            assertTrue("took " + elapsedMs + "ms", elapsedMs < 20000);
        } finally {
            document.close();
        }
    }

    /** regions x countries x 5 statuses x channels rows; 24 column leaves (2 years x 4 quarters x 3). */
    static PivotModel largeModel(int regions, int countries, int channels) {
        PivotSchema schema = PivotLargeRowsDemoTest.schema(Density.SPARSE);
        Random random = new Random(11);
        PivotModel.Builder builder = PivotModel.builder(schema);
        List<String> statuses = PivotLargeRowsDemoTest.STATUSES;
        for (int r = 0; r < regions; r++) {
            for (int c = 0; c < countries; c++) {
                for (String status : statuses) {
                    for (int ch = 0; ch < channels; ch++) {
                        List<String> rowPath = Arrays.asList("Region " + r, "R" + r + "-C" + c, status, "Ch " + ch);
                        for (String year : PivotLargeRowsDemoTest.YEARS) {
                            for (String quarter : PivotLargeRowsDemoTest.QUARTERS) {
                                for (String category : PivotLargeRowsDemoTest.CATEGORIES) {
                                    Map<String, PivotValue> measures = new LinkedHashMap<String, PivotValue>();
                                    long units = 1 + random.nextInt(500);
                                    measures.put("units", PivotValue.of(units, Aggregation.SUM));
                                    measures.put("revenue", PivotValue.of(units * 37, Aggregation.SUM));
                                    builder.record(new PivotRecord(new ArrayList<String>(rowPath),
                                            Arrays.asList(year, quarter, category), measures,
                                            new HashMap<String, Boolean>(), 1, false, false));
                                }
                            }
                        }
                    }
                }
            }
        }
        return builder.build();
    }
}
