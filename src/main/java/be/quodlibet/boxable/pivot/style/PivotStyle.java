package be.quodlibet.boxable.pivot.style;

import java.awt.Color;

import be.quodlibet.boxable.Cell;
import be.quodlibet.boxable.FontSet;
import be.quodlibet.boxable.FontStyle;
import be.quodlibet.boxable.HorizontalAlignment;
import be.quodlibet.boxable.VerticalAlignment;
import be.quodlibet.boxable.line.LineStyle;

/**
 * Cell formatting, configured up front and applied as cells are created.
 * <p>
 * Every property is optional: an unset property leaves whatever the cell
 * already has, which is what lets styles be layered, the more specific over the
 * more general.
 */
public final class PivotStyle {

    private Color textColor;
    private Color fillColor;
    private FontStyle fontStyle;
    private Float fontSize;
    private HorizontalAlignment align;
    private VerticalAlignment valign;
    private LineStyle borderStyle;
    private Float leftPadding;
    private Float rightPadding;
    private Float topPadding;
    private Float bottomPadding;

    private PivotStyle() {
    }

    public static PivotStyle create() {
        return new PivotStyle();
    }

    public PivotStyle textColor(Color textColor) {
        this.textColor = textColor;
        return this;
    }

    public PivotStyle fillColor(Color fillColor) {
        this.fillColor = fillColor;
        return this;
    }

    public PivotStyle fontStyle(FontStyle fontStyle) {
        this.fontStyle = fontStyle;
        return this;
    }

    public PivotStyle fontSize(float fontSize) {
        this.fontSize = fontSize;
        return this;
    }

    public PivotStyle align(HorizontalAlignment align) {
        this.align = align;
        return this;
    }

    public PivotStyle valign(VerticalAlignment valign) {
        this.valign = valign;
        return this;
    }

    public PivotStyle borderStyle(LineStyle borderStyle) {
        this.borderStyle = borderStyle;
        return this;
    }

    public PivotStyle padding(float padding) {
        return padding(padding, padding, padding, padding);
    }

    public PivotStyle padding(float left, float right, float top, float bottom) {
        this.leftPadding = left;
        this.rightPadding = right;
        this.topPadding = top;
        this.bottomPadding = bottom;
        return this;
    }

    /** A copy with this style's set properties laid over the given base. */
    public PivotStyle over(PivotStyle base) {
        PivotStyle merged = base == null ? create() : base.copy();
        if (textColor != null) {
            merged.textColor = textColor;
        }
        if (fillColor != null) {
            merged.fillColor = fillColor;
        }
        if (fontStyle != null) {
            merged.fontStyle = fontStyle;
        }
        if (fontSize != null) {
            merged.fontSize = fontSize;
        }
        if (align != null) {
            merged.align = align;
        }
        if (valign != null) {
            merged.valign = valign;
        }
        if (borderStyle != null) {
            merged.borderStyle = borderStyle;
        }
        if (leftPadding != null) {
            merged.leftPadding = leftPadding;
        }
        if (rightPadding != null) {
            merged.rightPadding = rightPadding;
        }
        if (topPadding != null) {
            merged.topPadding = topPadding;
        }
        if (bottomPadding != null) {
            merged.bottomPadding = bottomPadding;
        }
        return merged;
    }

    public PivotStyle copy() {
        PivotStyle copy = new PivotStyle();
        copy.textColor = textColor;
        copy.fillColor = fillColor;
        copy.fontStyle = fontStyle;
        copy.fontSize = fontSize;
        copy.align = align;
        copy.valign = valign;
        copy.borderStyle = borderStyle;
        copy.leftPadding = leftPadding;
        copy.rightPadding = rightPadding;
        copy.topPadding = topPadding;
        copy.bottomPadding = bottomPadding;
        return copy;
    }

    public void applyTo(Cell<?> cell, FontSet fontSet) {
        if (textColor != null) {
            cell.setTextColor(textColor);
        }
        if (fillColor != null) {
            cell.setFillColor(fillColor);
        }
        if (fontStyle != null && fontSet != null) {
            // Cell picks fontBold when it is flagged as a header cell and font
            // otherwise, so both are set to keep the resolved style either way.
            cell.setFont(fontSet.getFont(fontStyle));
            cell.setFontBold(fontSet.getFont(fontStyle));
        }
        if (fontSize != null) {
            cell.setFontSize(fontSize);
        }
        if (align != null) {
            cell.setAlign(align);
        }
        if (valign != null) {
            cell.setValign(valign);
        }
        if (borderStyle != null) {
            cell.setBorderStyle(borderStyle);
        }
        if (leftPadding != null) {
            cell.setLeftPadding(leftPadding);
        }
        if (rightPadding != null) {
            cell.setRightPadding(rightPadding);
        }
        if (topPadding != null) {
            cell.setTopPadding(topPadding);
        }
        if (bottomPadding != null) {
            cell.setBottomPadding(bottomPadding);
        }
    }

    /** May be {@code null}, meaning the layer leaves the fill unchanged. */
    public Color getFillColor() {
        return fillColor;
    }

    /** May be {@code null}, meaning the layer leaves the text color unchanged. */
    public Color getTextColor() {
        return textColor;
    }

    public FontStyle getFontStyle() {
        return fontStyle;
    }

    public Float getFontSize() {
        return fontSize;
    }
}
