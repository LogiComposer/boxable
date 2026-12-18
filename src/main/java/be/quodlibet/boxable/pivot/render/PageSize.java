package be.quodlibet.boxable.pivot.render;

import org.apache.pdfbox.pdmodel.common.PDRectangle;

/** Paper sizes in both orientations; Tabloid is 11 by 17 inches. */
public enum PageSize {

    A0(PDRectangle.A0),
    A1(PDRectangle.A1),
    A2(PDRectangle.A2),
    A3(PDRectangle.A3),
    A4(PDRectangle.A4),
    A5(PDRectangle.A5),
    A6(PDRectangle.A6),
    LETTER(PDRectangle.LETTER),
    LEGAL(PDRectangle.LEGAL),
    TABLOID(new PDRectangle(11f * 72f, 17f * 72f));

    private final PDRectangle portrait;

    PageSize(PDRectangle portrait) {
        this.portrait = portrait;
    }

    public PDRectangle portrait() {
        return new PDRectangle(portrait.getWidth(), portrait.getHeight());
    }

    public PDRectangle landscape() {
        return new PDRectangle(portrait.getHeight(), portrait.getWidth());
    }

    public PDRectangle of(Orientation orientation) {
        return orientation == Orientation.LANDSCAPE ? landscape() : portrait();
    }

    public float printableWidth(Orientation orientation, float margin) {
        return of(orientation).getWidth() - 2f * margin;
    }

    /** Smallest candidate wide enough for the width, or the largest if none fits. */
    public static PageSize smallestFitting(float requiredWidth, Orientation orientation, float margin,
            PageSize... candidates) {
        if (candidates.length == 0) {
            throw new IllegalArgumentException("At least one candidate page size is required");
        }
        PageSize best = null;
        PageSize largest = candidates[0];
        for (PageSize candidate : candidates) {
            float printable = candidate.printableWidth(orientation, margin);
            if (printable > largest.printableWidth(orientation, margin)) {
                largest = candidate;
            }
            if (printable >= requiredWidth
                    && (best == null || printable < best.printableWidth(orientation, margin))) {
                best = candidate;
            }
        }
        return best == null ? largest : best;
    }

    public enum Orientation {
        PORTRAIT, LANDSCAPE
    }
}
