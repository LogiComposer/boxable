package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

import com.fasterxml.jackson.databind.ObjectMapper;

import be.quodlibet.boxable.FontStyle;
import be.quodlibet.boxable.HorizontalAlignment;
import be.quodlibet.boxable.pivot.adapter.VisPayloadAdapter;
import be.quodlibet.boxable.pivot.render.PageSize;
import be.quodlibet.boxable.pivot.render.PivotRenderResult;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.pivot.style.PivotThemes;

/**
 * Renders the sample sales crosstab at every page size from A0 down to A4, plus
 * Legal and Tabloid. The same model drives all of them, so the only thing that
 * changes is how many report tables the pivot is split into.
 * <p>
 * Each case writes a PDF for visual review and asserts its panel count, which
 * makes this the regression test for the splitter as well as the demo.
 */
@RunWith(Parameterized.class)
public class PivotPageSizeDemoTest {

    private static final String OUTPUT_DIR = "target/pivot";

    private static PivotModel model;

    /**
     * A2 and A4 need one more panel than before: splitting now prefers to
     * keep a whole top-level column group together, and only breaks a group
     * into its children once it no longer fits any panel by itself, which
     * trades some packing density for groups that read as a unit. See the
     * class comment on {@code PanelSplitter}.
     */
    @Parameters(name = "{0} landscape -> {1} panel(s)")
    public static Collection<Object[]> pageSizes() {
        return Arrays.asList(new Object[][] {
                { PageSize.A0, 1 },
                { PageSize.A1, 2 },
                { PageSize.A2, 3 },
                { PageSize.TABLOID, 4 },
                { PageSize.A3, 4 },
                { PageSize.LEGAL, 4 },
                { PageSize.A4, 6 },
        });
    }

    @Parameter(0)
    public PageSize size;

    @Parameter(1)
    public int expectedPanels;

    @BeforeClass
    @SuppressWarnings("unchecked")
    public static void buildModel() throws IOException {
        InputStream in = PivotPageSizeDemoTest.class.getResourceAsStream("/pivot/sales-vis-payload.json");
        Map<String, Object> payload;
        try {
            payload = new ObjectMapper().readValue(in, Map.class);
        } finally {
            in.close();
        }
        model = VisPayloadAdapter.toModel(payload, salesSchema());
    }

    static PivotSchema salesSchema() {
        return PivotSchema.builder()
                .rowField("status", "Status")
                .rowField("region", "Region")
                .columnField("product", "Product")
                .columnField("salesperson", "Salesperson")
                .columnField("order_id", "Order")
                .measure(PivotMeasure.of("units_sold", "Units", Aggregation.SUM)
                        .format(Formatters.integer()).align(HorizontalAlignment.RIGHT))
                .measure(PivotMeasure.of("unit_price", "Price", Aggregation.SUM)
                        .format(Formatters.currency("$#,##0")).align(HorizontalAlignment.RIGHT))
                .measure(PivotMeasure.of("total_revenue", "Revenue", Aggregation.SUM)
                        .format(Formatters.currency("$#,##0.00")).align(HorizontalAlignment.RIGHT))
                .measure(PivotMeasure.of("calc_volume", "Volume", Aggregation.CALC)
                        .format(Formatters.decimal(2)).align(HorizontalAlignment.RIGHT))
                .measure(PivotMeasure.of("status", "Count", Aggregation.COUNT)
                        .format(Formatters.integer()).align(HorizontalAlignment.RIGHT))
                .rowAxisDensity(Density.DENSE)
                .columnAxisDensity(Density.SPARSE)
                .build();
    }

    static PivotTable.Builder salesPivot() {
        return PivotTable.builder()
                .model(model)
                .theme(PivotThemes.businessAnalytics())
                .title("Sales by Status and Region")
                .notAvailablePlaceholder("n/a")
                .ppeRule("_75bb24a1_0", PivotStyle.create()
                        .fillColor(new Color(214, 240, 214))
                        .fontStyle(FontStyle.BOLD));
    }

    @Test
    public void rendersTheSalesPivot() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = salesPivot()
                    .pageSize(size, PageSize.Orientation.LANDSCAPE)
                    .build()
                    .renderTo(document);

            System.out.println(size + " landscape: " + result.panelCount() + " panel(s), "
                    + result.pageCount() + " page(s), unsplit width "
                    + Math.round(result.unsplitWidth()) + "pt");

            assertEquals(size + " landscape panel count", expectedPanels, result.panelCount());
            // A continuation panel deliberately shares a page with the one
            // before it when there is room, so pages no longer track panels
            // one for one; only that at least one page was produced matters
            // here.
            assertTrue("at least one page must be produced", result.pageCount() >= 1);

            File file = new File(OUTPUT_DIR, "SalesPivot-" + size + "-landscape.pdf");
            file.getParentFile().mkdirs();
            document.save(file);
            assertTrue("expected a PDF at " + file, file.length() > 0);
        } finally {
            document.close();
        }
    }

    @Test
    public void narrowerPagesNeedAtLeastAsManyPanels() throws IOException {
        PDDocument document = new PDDocument();
        try {
            int panels = salesPivot()
                    .pageSize(size, PageSize.Orientation.LANDSCAPE)
                    .build()
                    .renderTo(document)
                    .panelCount();

            PDDocument wider = new PDDocument();
            try {
                int a0Panels = salesPivot()
                        .pageSize(PageSize.A0, PageSize.Orientation.LANDSCAPE)
                        .build()
                        .renderTo(wider)
                        .panelCount();
                assertTrue(size + " should not need fewer panels than A0", panels >= a0Panels);
            } finally {
                wider.close();
            }
        } finally {
            document.close();
        }
    }

    @Test
    public void everyPanelCarriesTheWholeBodyIncludingTheTotalRow() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = salesPivot()
                    .pageSize(size, PageSize.Orientation.LANDSCAPE)
                    .build()
                    .renderTo(document);

            assertEquals("2 statuses x 4 regions, dense", 8, result.layout().getRowAxis().getLeafCount());
            assertEquals("10 observed order paths, sparse", 10,
                    result.layout().getColumnAxis().getLeafCount());
            assertEquals("8 data rows plus the total row", 9, result.layout().getRows().getRows().size());
            assertTrue("the last row is the total row",
                    result.layout().getRows().getRows().get(8).isTotalRow());
        } finally {
            document.close();
        }
    }
}
