package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.Test;

import be.quodlibet.boxable.pivot.render.PageOrder;
import be.quodlibet.boxable.pivot.render.PageSize;
import be.quodlibet.boxable.pivot.render.PivotRenderResult;
import be.quodlibet.boxable.pivot.style.PivotThemes;

/**
 * The pivot paginates its own rows, so that the first row of every page
 * reprints its row group labels, and prints its pages in either order.
 * Uses the 500 row model: 4 row levels, 8 column panels on A4 landscape.
 */
public class PivotRowPaginationTest {

    private static final String HEADER_LINE = "Region Country Status Channel";

    /** Region, then country, each either plain (its group starts here) or continued. */
    private static final Pattern FULLY_LABELLED_ROW = Pattern.compile(
            "^(Americas|APAC|EMEA|LATAM|Nordics)( \\(cont\\.\\))? \\S+-C\\d( \\(cont\\.\\))? \\S.*");

    private static PDDocument render(PageOrder order, String suffix) throws IOException {
        PDDocument document = new PDDocument();
        PivotTable.Builder builder = PivotTable.builder()
                .model(PivotLargeRowsDemoTest.model(Density.SPARSE))
                .theme(PivotThemes.businessAnalytics())
                .title("Orders")
                .pageSize(PageSize.A4, PageSize.Orientation.LANDSCAPE)
                .pageOrder(order);
        if (suffix != null) {
            builder.continuedLabelSuffix(suffix);
        }
        assertEquals("Boxable broke a planned page itself", 0, builder.build().renderTo(document).unplannedPageBreaks());
        return document;
    }

    private static List<String> pageLines(PDDocument document, int page) throws IOException {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setSortByPosition(true);
        stripper.setStartPage(page);
        stripper.setEndPage(page);
        List<String> lines = new ArrayList<String>();
        for (String line : stripper.getText(document).split("\\r?\\n")) {
            lines.add(line.trim());
        }
        return lines;
    }

    /** The first body row of every table on every page, each one directly below the row field labels. */
    private static List<String> firstRowsOfEveryTable(PDDocument document) throws IOException {
        List<String> firstRows = new ArrayList<String>();
        for (int page = 1; page <= document.getNumberOfPages(); page++) {
            List<String> lines = pageLines(document, page);
            for (int i = 0; i < lines.size() - 1; i++) {
                if (lines.get(i).startsWith(HEADER_LINE)) {
                    firstRows.add("page " + page + ": " + lines.get(i + 1));
                }
            }
        }
        return firstRows;
    }

    private static void assertEveryPageOpensFullyLabelled(PDDocument document) throws IOException {
        List<String> firstRows = firstRowsOfEveryTable(document);
        assertTrue("expected a table on every page", firstRows.size() >= document.getNumberOfPages());
        for (String firstRow : firstRows) {
            String row = firstRow.substring(firstRow.indexOf(": ") + 2);
            assertTrue("row group labels missing on " + firstRow,
                    row.startsWith("Total") || FULLY_LABELLED_ROW.matcher(row).matches());
        }
    }

    @Test
    public void downThenOverOpensEveryPageWithItsRowLabels() throws IOException {
        PDDocument document = render(PageOrder.DOWN_THEN_OVER, null);
        try {
            assertEveryPageOpensFullyLabelled(document);
        } finally {
            document.close();
        }
    }

    @Test
    public void overThenDownOpensEveryPageWithItsRowLabels() throws IOException {
        PDDocument document = render(PageOrder.OVER_THEN_DOWN, null);
        try {
            assertEveryPageOpensFullyLabelled(document);
        } finally {
            document.close();
        }
    }

    /** A label reprinted because its group carries over says so; one that starts on the page does not. */
    @Test
    public void aContinuedLabelIsMarkedAndAStartingOneIsPlain() throws IOException {
        PDDocument document = render(PageOrder.DOWN_THEN_OVER, null);
        try {
            List<String> firstRows = firstRowsOfEveryTable(document);
            assertTrue("the very first row starts every group: " + firstRows.get(0),
                    firstRows.get(0).startsWith("page 1: APAC APAC-C1 Cancelled"));
            assertTrue("page 2 continues APAC / APAC-C2: " + firstRows.get(1),
                    firstRows.get(1).startsWith("page 2: APAC (cont.) APAC-C2 (cont.)"));
        } finally {
            document.close();
        }
    }

    @Test
    public void anEmptySuffixReprintsThePlainLabel() throws IOException {
        PDDocument document = render(PageOrder.DOWN_THEN_OVER, "");
        try {
            List<String> firstRows = firstRowsOfEveryTable(document);
            assertTrue(firstRows.get(1), firstRows.get(1).startsWith("page 2: APAC APAC-C2 "));
            for (String row : firstRows) {
                assertFalse(row, row.contains("(cont.)") && row.indexOf("(cont.)") < row.indexOf("Direct"));
            }
        } finally {
            document.close();
        }
    }

    private static String caption(PDDocument document, int page) throws IOException {
        for (String line : pageLines(document, page)) {
            if (line.startsWith("Orders")) {
                return line;
            }
        }
        throw new AssertionError("no caption on page " + page);
    }

    @Test
    public void downThenOverRunsThroughEveryRowBeforeTheNextPanel() throws IOException {
        PDDocument document = render(PageOrder.DOWN_THEN_OVER, null);
        try {
            assertTrue(caption(document, 1), caption(document, 1).contains("Rows 1–"));
            assertTrue(caption(document, 1), caption(document, 1).contains("Part 1 of 8"));
            assertTrue("page 2 continues panel 1 further down: " + caption(document, 2),
                    caption(document, 2).contains("Part 1 of 8") && !caption(document, 2).contains("Rows 1–"));
        } finally {
            document.close();
        }
    }

    @Test
    public void overThenDownRunsThroughEveryPanelBeforeTheNextRows() throws IOException {
        PDDocument document = render(PageOrder.OVER_THEN_DOWN, null);
        try {
            for (int page = 1; page <= 8; page++) {
                String caption = caption(document, page);
                assertTrue(caption, caption.contains("Rows 1–"));
                assertTrue(caption, caption.contains("Part " + page + " of 8"));
            }
            assertTrue("page 9 moves on to the next rows: " + caption(document, 9),
                    !caption(document, 9).contains("Rows 1–") && caption(document, 9).contains("Part 1 of 8"));
        } finally {
            document.close();
        }
    }

    /** With a single panel there is nothing to order, so both settings print the same pages. */
    @Test
    public void bothOrdersAgreeWhenThePivotFitsOnePanel() throws IOException {
        int[] pages = new int[2];
        PageOrder[] orders = { PageOrder.DOWN_THEN_OVER, PageOrder.OVER_THEN_DOWN };
        for (int i = 0; i < 2; i++) {
            PDDocument document = new PDDocument();
            try {
                PivotRenderResult result = PivotTable.builder()
                        .model(PivotLargeRowsDemoTest.model(Density.SPARSE))
                        .pageSize(PageSize.A0, PageSize.Orientation.LANDSCAPE)
                        .pageOrder(orders[i])
                        .build()
                        .renderTo(document);
                assertEquals(1, result.panelCount());
                pages[i] = result.pageCount();
            } finally {
                document.close();
            }
        }
        assertEquals(pages[0], pages[1]);
    }
}
