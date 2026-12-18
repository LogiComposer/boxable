package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Color;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.Test;

import be.quodlibet.boxable.pivot.render.PageSize;
import be.quodlibet.boxable.pivot.render.PivotRenderOptions;
import be.quodlibet.boxable.pivot.render.PivotRenderResult;
import be.quodlibet.boxable.pivot.render.PivotTableRenderer;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.pivot.style.PivotTheme;
import be.quodlibet.boxable.pivot.style.PivotThemes;
import be.quodlibet.boxable.pivot.style.RowGroupScope;

/**
 * A renderer holds no state between renders, and works from its own copy of
 * the options and theme, which are validated when it is made.
 */
public class PivotRendererReuseTest {

    private static final PivotModel MODEL = PivotLargeRowsDemoTest.model(Density.SPARSE);

    private static PivotRenderOptions a6Portrait() {
        return new PivotRenderOptions().model(MODEL).pageSize(PageSize.A6.of(PageSize.Orientation.PORTRAIT))
                .margin(20f);
    }

    private static PivotRenderResult render(PivotTableRenderer renderer, PDDocument document) throws IOException {
        return renderer.render(document);
    }

    // R7: no state between calls

    @Test
    public void renderingTwiceWithOneRendererGivesTheSameResult() throws IOException {
        PivotTableRenderer renderer = new PivotTableRenderer(a6Portrait());
        PDDocument first = new PDDocument();
        PDDocument second = new PDDocument();
        try {
            PivotRenderResult a = render(renderer, first);
            PivotRenderResult b = render(renderer, second);

            assertTrue("the A6 render needs the shrink fallback", a.fontScale() < 1f);
            assertEquals(a.fontScale(), b.fontScale(), 0f);
            assertEquals(a.pageCount(), b.pageCount());
            assertEquals(a.panelCount(), b.panelCount());
            assertEquals(0, b.unplannedPageBreaks());
        } finally {
            first.close();
            second.close();
        }
    }

    /** A render that had to shrink the font used to leave it shrunk for the next measurement. */
    @Test
    public void aShrunkRenderDoesNotChangeALaterMeasurement() throws IOException {
        PivotTableRenderer renderer = new PivotTableRenderer(a6Portrait());
        float before = renderer.measureUnsplitWidth();
        PDDocument document = new PDDocument();
        try {
            assertTrue(render(renderer, document).fontScale() < 1f);
        } finally {
            document.close();
        }
        assertEquals(before, renderer.measureUnsplitWidth(), 0f);
    }

    // M2: a renderer works from its own copy

    @Test
    public void changingTheOptionsAfterwardsDoesNotChangeTheRenderer() throws IOException {
        PivotRenderOptions options = new PivotRenderOptions().model(MODEL)
                .pageSize(PageSize.A4.of(PageSize.Orientation.LANDSCAPE)).title("Original title");
        PivotTableRenderer renderer = new PivotTableRenderer(options);
        options.title("Changed title").pageSize(PageSize.A2.of(PageSize.Orientation.LANDSCAPE));

        PDDocument document = new PDDocument();
        try {
            render(renderer, document);
            assertEquals(PageSize.A4.of(PageSize.Orientation.LANDSCAPE).getWidth(),
                    document.getPage(0).getMediaBox().getWidth(), 0.01f);
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("Original title"));
            assertTrue(!text.contains("Changed title"));
        } finally {
            document.close();
        }
    }

    @Test
    public void changingAThemeStyleAfterwardsDoesNotChangeTheRenderer() throws IOException {
        PivotStyle caption = PivotStyle.create().fontSize(8f);
        PivotTheme theme = PivotThemes.businessAnalytics().caption(caption);
        PivotTableRenderer renderer = new PivotTableRenderer(new PivotRenderOptions().model(MODEL).theme(theme)
                .pageSize(PageSize.A4.of(PageSize.Orientation.LANDSCAPE)).title("Orders"));
        float pages = pagesOf(renderer);

        // A caption this large would push rows onto more pages, were it seen.
        caption.fontSize(60f);
        assertEquals(pages, pagesOf(renderer), 0f);
    }

    private static int pagesOf(PivotTableRenderer renderer) throws IOException {
        PDDocument document = new PDDocument();
        try {
            return render(renderer, document).pageCount();
        } finally {
            document.close();
        }
    }

    @Test
    public void buildingAPivotDoesNotAddRulesToTheCallersTheme() {
        PivotTheme shared = PivotTheme.create();
        PivotTable.builder().model(MODEL).theme(shared)
                .ppeRule(PivotLargeRowsDemoTest.AT_RISK, PivotStyle.create().fillColor(Color.RED))
                .rowGroupRule("region", PivotLargeRowsDemoTest.AT_RISK, PivotStyle.create().fillColor(Color.RED), RowGroupScope.LABEL)
                .build();

        assertTrue(shared.getPpeRuleIds().isEmpty());
        assertTrue(shared.getRowGroupRules().isEmpty());
    }

    @Test
    public void aThemeCopyIsIndependentOfItsOriginal() {
        PivotStyle cell = PivotStyle.create().fontSize(7f);
        PivotTheme original = PivotTheme.create().dataCell(cell).ppeRule("hot", PivotStyle.create());
        PivotTheme copy = original.copy();
        cell.fontSize(30f);
        original.ppeRule("cold", PivotStyle.create());

        assertEquals(Float.valueOf(7f), copy.resolveDataCell("m", 0, false, false, null).getFontSize());
        assertEquals(Collections.singleton("hot"), copy.getPpeRuleIds());
        assertNotSame(original.resolveCaption(), copy.resolveCaption());
    }

    // R8: options are validated

    @Test
    public void invalidOptionValuesAreRejectedWhenSet() {
        PivotRenderOptions options = new PivotRenderOptions();
        assertRejected(() -> options.margin(-1f), "margin");
        assertRejected(() -> options.rowHeight(0f), "rowHeight");
        assertRejected(() -> options.headerRowHeight(Float.NaN), "headerRowHeight");
        assertRejected(() -> options.minFontSize(0f), "minFontSize");
        assertRejected(() -> options.minBodyRowsBeforeBreak(0), "minBodyRowsBeforeBreak");
        assertRejected(() -> options.theme(null), "theme");
        assertRejected(() -> options.pageSize(null), "pageSize");
        assertRejected(() -> options.columnWidth(Arrays.asList("2025"), -5f), "columnWidth");
    }

    @Test
    public void inconsistentOptionsAreRejectedWhenTheRendererIsMade() {
        assertRejected(() -> new PivotTableRenderer(new PivotRenderOptions().model(MODEL).minColumnWidth(80f)
                .maxColumnWidth(40f)), "minColumnWidth");
        assertRejected(() -> new PivotTableRenderer(new PivotRenderOptions().model(MODEL)
                .pageSize(new PDRectangle(100f, 400f)).margin(60f)), "no width");
        assertRejected(() -> new PivotTableRenderer(new PivotRenderOptions().model(MODEL)
                .pageSize(new PDRectangle(400f, 60f)).margin(10f)), "no room");
        assertRejected(() -> new PivotTableRenderer(new PivotRenderOptions()), "model");
    }

    /**
     * The documented contract: a fixed width is not held to the minimum
     * column width; only header labels may widen it, to fit their words.
     */
    @Test
    public void aFixedColumnWidthIsUsedExactly() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotRenderResult result = new PivotTableRenderer(new PivotRenderOptions().model(MODEL)
                    .pageSize(PageSize.A4.of(PageSize.Orientation.LANDSCAPE)).minColumnWidth(34f)
                    .columnWidth(Arrays.asList("2025", "Q1", "Hardware"), 24f)).render(document);

            float width = result.layout().getColumns().getLeafColumns().get(0).getWidth();
            assertTrue("fixed at 24pt, below the 34pt minimum, was " + width, width >= 24f && width < 34f);
            assertNull(result.layout().recordAt(Arrays.asList("nowhere"), Arrays.asList("2025", "Q1", "Hardware")));
        } finally {
            document.close();
        }
    }

    private interface Action {
        void run() throws Exception;
    }

    private static void assertRejected(Action action, String messagePart) {
        try {
            action.run();
            fail("expected an IllegalArgumentException mentioning " + messagePart);
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains(messagePart));
        } catch (Exception other) {
            throw new AssertionError("unexpected " + other, other);
        }
    }
}
