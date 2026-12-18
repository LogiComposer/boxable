package be.quodlibet.boxable.pivot.render;

import be.quodlibet.boxable.FontSet;
import be.quodlibet.boxable.FontStyle;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.utils.FontUtils;

/**
 * Text measurement at one font scale. Immutable: the shrink-to-fit fallback
 * makes a new instance per attempt rather than changing a shared scale.
 */
final class PivotTextMetrics {

    /** Horizontal padding and border allowance added to every measured string. */
    static final float CELL_SLACK = 7f;

    /** Nominal font size assumed wherever a style leaves its size unset. */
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

    /**
     * Multiplies every measured and applied font size, and the fixed width
     * floors sized for the nominal font. 1 unless the pivot did not fit even
     * after splitting into panels.
     */
    float fontScale() {
        return fontScale;
    }

    /** The style's font size, or the nominal size where it sets none, at this scale. */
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
