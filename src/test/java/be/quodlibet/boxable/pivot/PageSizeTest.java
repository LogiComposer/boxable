package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.BeforeClass;
import org.junit.Test;

import be.quodlibet.boxable.pivot.render.PageSize;
import be.quodlibet.boxable.pivot.render.PageSize.Orientation;
import be.quodlibet.boxable.pivot.render.PivotRenderResult;

public class PageSizeTest {

    private static final float TOLERANCE = 1f;

    @BeforeClass
    public static void buildModel() throws IOException {
        PivotPageSizeDemoTest.buildModel();
    }

    @Test
    public void tabloidIsElevenBySeventeenInches() {
        PDRectangle portrait = PageSize.TABLOID.portrait();

        assertEquals(792f, portrait.getWidth(), TOLERANCE);
        assertEquals(1224f, portrait.getHeight(), TOLERANCE);
    }

    @Test
    public void legalComesStraightFromPdfBox() {
        assertEquals(PDRectangle.LEGAL.getWidth(), PageSize.LEGAL.portrait().getWidth(), TOLERANCE);
        assertEquals(PDRectangle.LEGAL.getHeight(), PageSize.LEGAL.portrait().getHeight(), TOLERANCE);
    }

    @Test
    public void landscapeSwapsTheDimensions() {
        for (PageSize size : PageSize.values()) {
            PDRectangle portrait = size.portrait();
            PDRectangle landscape = size.landscape();

            assertEquals(size + " width", portrait.getHeight(), landscape.getWidth(), TOLERANCE);
            assertEquals(size + " height", portrait.getWidth(), landscape.getHeight(), TOLERANCE);
            assertTrue(size + " landscape must be wider than tall",
                    landscape.getWidth() >= landscape.getHeight());
        }
    }

    @Test
    public void landscapeWidthsMatchThePlannedGeometry() {
        assertEquals(3370f, PageSize.A0.landscape().getWidth(), TOLERANCE);
        assertEquals(2384f, PageSize.A1.landscape().getWidth(), TOLERANCE);
        assertEquals(1684f, PageSize.A2.landscape().getWidth(), TOLERANCE);
        assertEquals(1224f, PageSize.TABLOID.landscape().getWidth(), TOLERANCE);
        assertEquals(1191f, PageSize.A3.landscape().getWidth(), TOLERANCE);
        assertEquals(1008f, PageSize.LEGAL.landscape().getWidth(), TOLERANCE);
        assertEquals(842f, PageSize.A4.landscape().getWidth(), TOLERANCE);
    }

    @Test
    public void printableWidthRemovesBothMargins() {
        assertEquals(3330f, PageSize.A0.printableWidth(Orientation.LANDSCAPE, 20f), TOLERANCE);
        assertEquals(802f, PageSize.A4.printableWidth(Orientation.LANDSCAPE, 20f), TOLERANCE);
    }

    @Test
    public void smallestFittingPrefersTheTightestPageThatHoldsTheWidth() {
        PageSize[] candidates = { PageSize.A4, PageSize.A3, PageSize.A2, PageSize.A1, PageSize.A0 };

        assertEquals(PageSize.A4, PageSize.smallestFitting(700f, Orientation.LANDSCAPE, 20f, candidates));
        assertEquals(PageSize.A2, PageSize.smallestFitting(1200f, Orientation.LANDSCAPE, 20f, candidates));
        assertEquals(PageSize.A0, PageSize.smallestFitting(2900f, Orientation.LANDSCAPE, 20f, candidates));
    }

    @Test
    public void smallestFittingFallsBackToTheLargestWhenNothingFits() {
        PageSize[] candidates = { PageSize.A4, PageSize.A3 };

        assertEquals(PageSize.A3,
                PageSize.smallestFitting(99999f, Orientation.LANDSCAPE, 20f, candidates));
    }

    @Test
    public void automaticSizingPicksTheSmallestPageThatAvoidsSplitting() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotPageSizeDemoTest.salesPivot()
                    .autoPageSize(Orientation.LANDSCAPE,
                            PageSize.A4, PageSize.A3, PageSize.A2, PageSize.A1, PageSize.A0)
                    .build()
                    .renderTo(document);

            assertEquals("2870pt only fits A0 landscape", 1, result.panelCount());
            assertEquals(PageSize.A0.landscape().getWidth(),
                    document.getPage(0).getMediaBox().getWidth(), TOLERANCE);
        } finally {
            document.close();
        }
    }

    @Test
    public void a4PortraitIsTheLowerBoundAndStillRenders() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = PivotPageSizeDemoTest.salesPivot()
                    .pageSize(PageSize.A4, Orientation.PORTRAIT)
                    .build()
                    .renderTo(document);

            assertEquals("one column block per panel", 10, result.panelCount());

            File file = new File("target/pivot", "SalesPivot-A4-portrait.pdf");
            file.getParentFile().mkdirs();
            document.save(file);
            assertTrue(file.length() > 0);
        } finally {
            document.close();
        }
    }
}
