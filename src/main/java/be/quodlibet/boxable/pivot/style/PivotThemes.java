package be.quodlibet.boxable.pivot.style;

import java.awt.Color;

import be.quodlibet.boxable.FontStyle;
import be.quodlibet.boxable.HorizontalAlignment;
import be.quodlibet.boxable.VerticalAlignment;
import be.quodlibet.boxable.line.LineStyle;

/**
 * Ready made themes, so a report looks deliberate without configuring every slot.
 */
public final class PivotThemes {

    private static final Color HEADER_DARK = new Color(38, 70, 102);
    private static final Color HEADER_MID = new Color(79, 129, 189);
    private static final Color HEADER_LIGHT = new Color(141, 180, 226);
    private static final Color HEADER_FAINT = new Color(197, 217, 241);
    private static final Color ROW_BAND = new Color(242, 242, 242);
    private static final Color TOTAL_FILL = new Color(255, 242, 204);
    private static final Color RULE = new Color(150, 150, 150);
    private static final Color MUTED_TEXT = new Color(140, 140, 140);

    private PivotThemes() {
    }

    /**
     * A conventional business report: dark headers fading lighter with depth,
     * banded rows, a highlighted total row, and muted placeholders.
     */
    public static PivotTheme businessAnalytics() {
        LineStyle rule = new LineStyle(RULE, 0.5f);

        return PivotTheme.create()
                .columnHeader(PivotStyle.create()
                        .fontStyle(FontStyle.BOLD)
                        .fontSize(7f)
                        .textColor(Color.WHITE)
                        .fillColor(HEADER_MID)
                        .align(HorizontalAlignment.CENTER)
                        .valign(VerticalAlignment.MIDDLE)
                        .borderStyle(rule)
                        .padding(2f))
                .columnHeader(0, PivotStyle.create().fillColor(HEADER_DARK).fontSize(8f))
                .columnHeader(1, PivotStyle.create().fillColor(HEADER_MID))
                .columnHeader(2, PivotStyle.create().fillColor(HEADER_LIGHT).textColor(Color.BLACK))
                .rowHeader(PivotStyle.create()
                        .fontStyle(FontStyle.BOLD)
                        .fontSize(7f)
                        .fillColor(HEADER_FAINT)
                        .align(HorizontalAlignment.LEFT)
                        .valign(VerticalAlignment.MIDDLE)
                        .borderStyle(rule)
                        .padding(3f))
                .dataCell(PivotStyle.create()
                        .fontStyle(FontStyle.REGULAR)
                        .fontSize(7f)
                        .textColor(Color.BLACK)
                        .align(HorizontalAlignment.RIGHT)
                        .valign(VerticalAlignment.MIDDLE)
                        .borderStyle(rule)
                        .padding(2f))
                .rowBands(PivotStyle.create().fillColor(Color.WHITE),
                        PivotStyle.create().fillColor(ROW_BAND))
                .totalRow(PivotStyle.create()
                        .fontStyle(FontStyle.BOLD)
                        .fillColor(TOTAL_FILL))
                .notAvailableCell(PivotStyle.create()
                        .textColor(MUTED_TEXT)
                        .fontStyle(FontStyle.ITALIC)
                        .align(HorizontalAlignment.CENTER))
                .caption(PivotStyle.create()
                        .fontStyle(FontStyle.BOLD)
                        .fontSize(9f)
                        .textColor(HEADER_DARK)
                        .align(HorizontalAlignment.LEFT)
                        .padding(2f));
    }

    /** No fills and hairline rules, for reports that will be photocopied. */
    public static PivotTheme minimal() {
        LineStyle rule = new LineStyle(Color.BLACK, 0.25f);

        return PivotTheme.create()
                .columnHeader(PivotStyle.create()
                        .fontStyle(FontStyle.BOLD)
                        .fontSize(7f)
                        .align(HorizontalAlignment.CENTER)
                        .valign(VerticalAlignment.MIDDLE)
                        .borderStyle(rule)
                        .padding(2f))
                .rowHeader(PivotStyle.create()
                        .fontStyle(FontStyle.BOLD)
                        .fontSize(7f)
                        .align(HorizontalAlignment.LEFT)
                        .valign(VerticalAlignment.MIDDLE)
                        .borderStyle(rule)
                        .padding(3f))
                .dataCell(PivotStyle.create()
                        .fontStyle(FontStyle.REGULAR)
                        .fontSize(7f)
                        .align(HorizontalAlignment.RIGHT)
                        .valign(VerticalAlignment.MIDDLE)
                        .borderStyle(rule)
                        .padding(2f))
                .totalRow(PivotStyle.create().fontStyle(FontStyle.BOLD))
                .notAvailableCell(PivotStyle.create()
                        .textColor(MUTED_TEXT)
                        .align(HorizontalAlignment.CENTER))
                .caption(PivotStyle.create().fontStyle(FontStyle.BOLD).fontSize(9f).padding(2f));
    }
}
