package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameter;
import org.junit.runners.Parameterized.Parameters;

import be.quodlibet.boxable.pivot.layout.PanelSplitter;
import be.quodlibet.boxable.pivot.render.PageSize;
import be.quodlibet.boxable.pivot.render.PageSize.Orientation;
import be.quodlibet.boxable.pivot.render.PivotRenderResult;
import be.quodlibet.boxable.pivot.style.PivotThemes;

/**
 * Every supported page size in both orientations, for a small and a large
 * pivot. Each render must succeed, produce pages of exactly the requested
 * size and orientation, and keep every panel within the printable width.
 */
@RunWith(Parameterized.class)
public class PivotOrientationMatrixTest {

    private static final String OUTPUT_DIR = "target/pivot/orientation";
    private static final float MARGIN = 20f;

    private static PivotModel salesModel;
    private static PivotModel largeModel;

    @Parameters(name = "{0} {1} {2}")
    public static Collection<Object[]> cases() {
        List<Object[]> cases = new ArrayList<Object[]>();
        for (String model : new String[] { "sales", "large" }) {
            for (PageSize size : PageSize.values()) {
                for (Orientation orientation : Orientation.values()) {
                    cases.add(new Object[] { model, size, orientation });
                }
            }
        }
        return cases;
    }

    @Parameter(0)
    public String modelName;

    @Parameter(1)
    public PageSize size;

    @Parameter(2)
    public Orientation orientation;

    @BeforeClass
    public static void buildModels() throws IOException {
        PivotPageSizeDemoTest.buildModel();
        salesModel = PivotPageSizeDemoTest.salesPivot().build().getOptions().getModel();
        largeModel = PivotLargeRowsDemoTest.model(Density.SPARSE);
    }

    @Test
    public void rendersOnEveryPageSizeAndOrientation() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotTable.builder()
                    .model("sales".equals(modelName) ? salesModel : largeModel)
                    .theme(PivotThemes.businessAnalytics())
                    .title("Orientation check")
                    .margin(MARGIN)
                    .pageSize(size, orientation)
                    .build()
                    .renderTo(document);

            PDRectangle expected = size.of(orientation);
            assertTrue("at least one page", document.getNumberOfPages() >= 1);
            for (PDPage page : document.getPages()) {
                assertEquals("page width", expected.getWidth(), page.getMediaBox().getWidth(), 0.01f);
                assertEquals("page height", expected.getHeight(), page.getMediaBox().getHeight(), 0.01f);
            }
            float printable = expected.getWidth() - 2f * MARGIN;
            for (PanelSplitter.Panel panel : result.layout().getPanels()) {
                assertTrue(panel + " is " + panel.getTableWidth() + "pt, wider than " + printable + "pt",
                        panel.getTableWidth() <= printable + 0.01f);
            }

            assertNoHeaderStrandedAtPageFoot(document);
            assertEquals("Boxable broke a planned page itself", 0, result.unplannedPageBreaks());

            System.out.println(modelName + " " + size + " " + orientation + ": panels=" + result.panelCount()
                    + ", pages=" + result.pageCount() + ", fontScale=" + result.fontScale());

            File file = new File(OUTPUT_DIR, modelName + "-" + size + "-" + orientation.name().toLowerCase()
                    + ".pdf");
            file.getParentFile().mkdirs();
            document.save(file);
        } finally {
            document.close();
        }
    }

    /**
     * Every table caption on a page must be followed on that same page by the
     * row field labels, which sit in the last header row. A caption without
     * them means the table's header was split from its body by a page break.
     */
    private void assertNoHeaderStrandedAtPageFoot(PDDocument document) throws IOException {
        String rowFieldLabel = "sales".equals(modelName) ? "Status" : "Region";
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        for (int page = 1; page <= document.getNumberOfPages(); page++) {
            stripper.setStartPage(page);
            stripper.setEndPage(page);
            String text = stripper.getText(document);
            int caption = text.lastIndexOf("Orientation check");
            if (caption >= 0) {
                assertTrue("page " + page + " ends with a table header and no body",
                        text.indexOf(rowFieldLabel, caption) > caption);
            }
        }
    }
}
