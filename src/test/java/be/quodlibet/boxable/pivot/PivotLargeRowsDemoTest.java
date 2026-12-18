package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.Test;

import be.quodlibet.boxable.FontStyle;
import be.quodlibet.boxable.pivot.render.PageOrder;
import be.quodlibet.boxable.pivot.render.PageSize;
import be.quodlibet.boxable.pivot.render.PivotRenderResult;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.pivot.style.RowGroupScope;
import be.quodlibet.boxable.pivot.style.PivotThemes;

/**
 * A 500 row crosstab with four row levels and three column levels, rendered
 * at several page sizes to show how a long pivot paginates vertically while
 * also splitting into panels horizontally.
 * <p>
 * Rows: Region(5) x Country(4 per region) x Status(5) x Channel(5) = 500 real
 * paths. With a SPARSE row axis that is 500 rows; with DENSE the axis crosses
 * all 20 countries with all 5 regions, producing 2,500 rows, 2,000 of them empty.
 * Columns: Year(2) x Quarter(4) x Category(3) = 24 leaves, sparse, each with
 * two measures, so 48 measure columns.
 */
public class PivotLargeRowsDemoTest {

    private static final String OUTPUT_DIR = "target/pivot";

    static final List<String> REGIONS = Arrays.asList("Americas", "APAC", "EMEA", "LATAM", "Nordics");
    static final List<String> STATUSES = Arrays.asList("Cancelled", "Completed", "On Hold", "Pending",
            "Returned");
    static final List<String> CHANNELS = Arrays.asList("Direct", "Online", "Partner", "Retail", "Wholesale");
    static final List<String> YEARS = Arrays.asList("2025", "2026");
    static final List<String> QUARTERS = Arrays.asList("Q1", "Q2", "Q3", "Q4");
    static final List<String> CATEGORIES = Arrays.asList("Hardware", "Services", "Software");

    /** Flag set on some Returned/Retail records of a few countries: colors those Country groups. */
    static final String AT_RISK = "at_risk";
    static final List<String> AT_RISK_COUNTRIES = Arrays.asList("APAC-C2", "EMEA-C3", "LATAM-C4");
    /** Flag set on the Pending/Direct records of Nordics: colors every Nordics Pending status band. */
    static final String PRIORITY = "priority";

    static PivotSchema schema(Density rowDensity) {
        return PivotSchema.builder()
                .rowField("region", "Region")
                .rowField("country", "Country")
                .rowField("status", "Status")
                .rowField("channel", "Channel")
                .columnField("year", "Year")
                .columnField("quarter", "Quarter")
                .columnField("category", "Category")
                .measure(PivotMeasure.of("units", "Units", Aggregation.SUM).format(Formatters.integer()))
                .measure(PivotMeasure.of("revenue", "Revenue", Aggregation.SUM)
                        .format(Formatters.currency("$#,##0")))
                .rowAxisDensity(rowDensity)
                .columnAxisDensity(Density.SPARSE)
                .build();
    }

    static PivotModel model(Density rowDensity) {
        Random random = new Random(42);
        PivotModel.Builder builder = PivotModel.builder(schema(rowDensity));
        Map<List<String>, long[]> totals = new LinkedHashMap<List<String>, long[]>();

        for (String region : REGIONS) {
            for (int c = 1; c <= 4; c++) {
                String country = region + "-C" + c;
                for (String status : STATUSES) {
                    for (String channel : CHANNELS) {
                        List<String> rowPath = Arrays.asList(region, country, status, channel);
                        for (String year : YEARS) {
                            for (String quarter : QUARTERS) {
                                for (String category : CATEGORIES) {
                                    // About one intersection in eight is missing, to show blanks.
                                    if (random.nextInt(8) == 0) {
                                        continue;
                                    }
                                    List<String> columnPath = Arrays.asList(year, quarter, category);
                                    long units = 1 + random.nextInt(500);
                                    long revenue = units * (20 + random.nextInt(400));
                                    builder.record(record(rowPath, columnPath, units, revenue, false,
                                            revenue > 150000));
                                    long[] t = totals.get(columnPath);
                                    if (t == null) {
                                        t = new long[2];
                                        totals.put(columnPath, t);
                                    }
                                    t[0] += units;
                                    t[1] += revenue;
                                }
                            }
                        }
                    }
                }
            }
        }
        for (Map.Entry<List<String>, long[]> total : totals.entrySet()) {
            builder.record(record(Collections.<String> emptyList(), total.getKey(), total.getValue()[0],
                    total.getValue()[1], true, false));
        }
        return builder.build();
    }

    private static PivotRecord record(List<String> rowPath, List<String> columnPath, long units, long revenue,
            boolean total, boolean highlight) {
        Map<String, PivotValue> measures = new LinkedHashMap<String, PivotValue>();
        measures.put("units", PivotValue.of(units, Aggregation.SUM));
        measures.put("revenue", PivotValue.of(revenue, Aggregation.SUM));
        Map<String, Boolean> ppe = new LinkedHashMap<String, Boolean>();
        ppe.put("high_revenue", highlight);
        if (!total) {
            ppe.put(AT_RISK, AT_RISK_COUNTRIES.contains(rowPath.get(1)) && "Returned".equals(rowPath.get(2))
                    && "Retail".equals(rowPath.get(3)));
            ppe.put(PRIORITY, "Nordics".equals(rowPath.get(0)) && "Pending".equals(rowPath.get(2))
                    && "Direct".equals(rowPath.get(3)));
        }
        return new PivotRecord(new ArrayList<String>(rowPath), new ArrayList<String>(columnPath), measures, ppe,
                1, total, false);
    }

    private PivotRenderResult render(PageSize size, Density rowDensity, String fileName) throws IOException {
        return render(size, rowDensity, PageOrder.DOWN_THEN_OVER, fileName);
    }

    static PivotRenderResult render(PageSize size, Density rowDensity, PageOrder order, String fileName)
            throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotTable.builder()
                    .model(model(rowDensity))
                    .theme(PivotThemes.businessAnalytics())
                    .title("Orders by Region / Country / Status / Channel")
                    .pageSize(size, PageSize.Orientation.LANDSCAPE)
                    .pageOrder(order)
                    .ppeRule("high_revenue", PivotStyle.create()
                            .fillColor(new Color(214, 240, 214)).fontStyle(FontStyle.BOLD))
                    .build()
                    .renderTo(document);

            assertEquals("Boxable broke a planned page itself", 0, result.unplannedPageBreaks());
            File file = new File(OUTPUT_DIR, fileName);
            file.getParentFile().mkdirs();
            document.save(file);

            System.out.println(fileName + ": rows=" + result.layout().getRows().getRows().size()
                    + ", columnLeaves=" + result.layout().getColumnAxis().getLeafCount()
                    + ", measureColumns=" + result.layout().getColumns().getLeafColumns().size()
                    + ", panels=" + result.panelCount() + ", pages=" + result.pageCount()
                    + ", unsplitWidth=" + Math.round(result.unsplitWidth()) + "pt"
                    + ", fontScale=" + result.fontScale());
            return result;
        } finally {
            document.close();
        }
    }

    @Test
    public void rendersFiveHundredRowsOnA4() throws IOException {
        PivotRenderResult result = render(PageSize.A4, Density.SPARSE, "LargePivot-500rows-A4-landscape-down-then-over.pdf");
        assertEquals("500 data rows plus the total row", 501, result.layout().getRows().getRows().size());
        assertTrue(result.panelCount() > 1);
    }

    @Test
    public void rendersFiveHundredRowsOnA4OverThenDown() throws IOException {
        PivotRenderResult result = render(PageSize.A4, Density.SPARSE, PageOrder.OVER_THEN_DOWN,
                "LargePivot-500rows-A4-landscape-over-then-down.pdf");
        assertTrue(result.panelCount() > 1);
    }

    /**
     * Row groups colored from payload flags: a flagged Country colors its
     * label column only, a flagged Status colors its whole band of rows.
     */
    @Test
    public void colorsRowGroupsFromDataFlags() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotTable.builder()
                    .model(model(Density.SPARSE))
                    .theme(PivotThemes.businessAnalytics())
                    .title("Orders by Region / Country / Status / Channel")
                    .pageSize(PageSize.A4, PageSize.Orientation.LANDSCAPE)
                    .ppeRule("high_revenue", PivotStyle.create()
                            .fillColor(new Color(214, 240, 214)).fontStyle(FontStyle.BOLD))
                    .rowGroupRule("country", AT_RISK, PivotStyle.create()
                            .fillColor(new Color(255, 205, 160)).textColor(new Color(150, 50, 0)),
                            RowGroupScope.LABEL)
                    .rowGroupRule("status", PRIORITY, PivotStyle.create()
                            .fillColor(new Color(255, 243, 176)), RowGroupScope.BAND)
                    .build()
                    .renderTo(document);
            assertEquals(0, result.unplannedPageBreaks());
            File file = new File(OUTPUT_DIR, "LargePivot-500rows-A4-row-group-rules.pdf");
            file.getParentFile().mkdirs();
            document.save(file);
            assertTrue(result.pageCount() > 1);
        } finally {
            document.close();
        }
    }

    @Test
    public void rendersFiveHundredRowsOnA2() throws IOException {
        render(PageSize.A2, Density.SPARSE, "LargePivot-500rows-A2-landscape.pdf");
    }

    @Test
    public void rendersFiveHundredRowsOnA0() throws IOException {
        render(PageSize.A0, Density.SPARSE, "LargePivot-500rows-A0-landscape.pdf");
    }

    @Test
    public void denseRowAxisCrossesUnrelatedLevels() throws IOException {
        PivotRenderResult result = render(PageSize.A2, Density.DENSE, "LargePivot-dense-A2-landscape.pdf");
        assertEquals("5 x 20 x 5 x 5 dense rows plus the total row", 2501,
                result.layout().getRows().getRows().size());
    }
}
