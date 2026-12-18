package be.quodlibet.boxable.pivot.render;

import be.quodlibet.boxable.FontSet;
import be.quodlibet.boxable.FontStyle;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.utils.FontUtils;

/** Measures text at one font scale. */
final class PivotTextMetrics {

    /** Padding and border added to every measured string. */
    static final float CELL_SLACK = 7f;

    /** Font size used when a style sets none. */
    static final float BASE_FONT_SIZE = 7f;

    private final FontSet fontSet;
    private final float fontScale;

    PivotTextMetrics(FontSet fontSet, float fontScale) {
        this.fontSet = fontSet;
        this.fontScale = fontScale;
    }

    FontSet fontSet() {
        return fontSet;
    }

    /** Multiplier for all font sizes and width floors; below 1 only when shrinking to fit. */
    float fontScale() {
        return fontScale;
    }

    /** The style's font size, or the default, at this scale. */
    float fontSize(PivotStyle style) {
        Float size = style.getFontSize();
        return (size == null ? BASE_FONT_SIZE : size) * fontScale;
    }

    float textWidth(String text, FontStyle fontStyle, float fontSize) {
        if (text == null || text.isEmpty()) {
            return 0f;
        }
        return FontUtils.getStringWidth(fontSet.getFont(fontStyle), text, fontSize);
    }
}
