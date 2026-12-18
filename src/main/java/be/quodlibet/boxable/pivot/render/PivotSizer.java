package be.quodlibet.boxable.pivot.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import be.quodlibet.boxable.FontStyle;
import be.quodlibet.boxable.pivot.PivotField;
import be.quodlibet.boxable.pivot.PivotMeasure;
import be.quodlibet.boxable.pivot.PivotRecord;
import be.quodlibet.boxable.pivot.PivotTooWideException;
import be.quodlibet.boxable.pivot.layout.AxisNode;
import be.quodlibet.boxable.pivot.layout.ColumnMetrics;
import be.quodlibet.boxable.pivot.layout.ColumnModel;
import be.quodlibet.boxable.pivot.layout.PivotLayout;
import be.quodlibet.boxable.pivot.layout.RowModel;
import be.quodlibet.boxable.pivot.style.PivotStyle;

/**
 * Sizes columns and row header columns from their content, and builds the
 * layout, shrinking the font uniformly when a column cannot fit even alone on
 * a panel. Holds only immutable inputs: every attempt keeps its own state, so
 * one sizer serves any number of renders.
 */
final class PivotSizer {

    /** Each shrink attempt reduces the effective font size by this fraction. */
    private static final float SHRINK_STEP = 0.85f;

    private final RenderSettings settings;
    private final Map<List<String>, List<PivotRecord>> recordsByColumn;

    PivotSizer(RenderSettings settings) {
        this.settings = settings;
        this.recordsByColumn = indexByColumn(settings);
    }

    private static Map<List<String>, List<PivotRecord>> indexByColumn(RenderSettings settings) {
        Map<List<String>, List<PivotRecord>> index = new HashMap<List<String>, List<PivotRecord>>();
        for (PivotRecord record : settings.model.getDataRecords()) {
            List<PivotRecord> bucket = index.get(record.getColumnPath());
            if (bucket == null) {
                bucket = new ArrayList<PivotRecord>();
                index.put(record.getColumnPath(), bucket);
            }
            bucket.add(record);
        }
        return index;
    }

    /** A built layout, the text scale it was sized at, and what measuring needs from sizing. */
    static final class Sized {

        final PivotLayout layout;
        final PivotTextMetrics text;
        private final Map<AxisNode, Map<String, Float>> widestBoldValue;

        Sized(PivotLayout layout, PivotTextMetrics text, Map<AxisNode, Map<String, Float>> widestBoldValue) {
            this.layout = layout;
            this.text = text;
            this.widestBoldValue = widestBoldValue;
        }

        /**
         * The column's widest value set in bold, as a flagged style may be;
         * unknown counts as unbounded, so the column is treated as wrapping.
         */
        float widestValue(ColumnModel.LeafColumn column) {
            Map<String, Float> byMeasure = widestBoldValue.get(column.getColumnLeaf());
            Float width = byMeasure == null ? null : byMeasure.get(column.getMeasure().getId());
            return width == null ? Float.MAX_VALUE / 4f : width;
        }
    }

    /** Width the pivot would need as a single table: laid out against an unbounded width. */
    float unsplitWidth() {
        return new Attempt(1f).build(Float.MAX_VALUE / 4f).layout.getUnsplitWidth();
    }

    /**
     * Builds the layout at full size, and only if a column cannot fit even
     * alone does it retry at a smaller uniform font size, down to the minimum
     * font size. Below that floor the first, most informative "too wide"
     * error is raised instead of shrinking text past readability.
     */
    Sized size() {
        float fontScale = 1f;
        PivotTooWideException firstFailure = null;
        while (true) {
            try {
                return new Attempt(fontScale).build(settings.printableWidth());
            } catch (PivotTooWideException tooWide) {
                if (firstFailure == null) {
                    firstFailure = tooWide;
                }
                float nextFontSize = PivotTextMetrics.BASE_FONT_SIZE * fontScale * SHRINK_STEP;
                if (nextFontSize < settings.minFontSize) {
                    throw firstFailure;
                }
                fontScale = nextFontSize / PivotTextMetrics.BASE_FONT_SIZE;
            }
        }
    }

    /** One sizing pass at one font scale. */
    private final class Attempt implements ColumnMetrics, RowModel.RowHeaderMetrics {

        private final PivotTextMetrics text;
        private final Map<AxisNode, Map<String, Float>> widestBoldValue = new IdentityHashMap<AxisNode, Map<String, Float>>();

        Attempt(float fontScale) {
            this.text = new PivotTextMetrics(settings.fontSet, fontScale);
        }

        Sized build(float printableWidth) {
            PivotLayout layout = PivotLayout.build(settings.model, this, this, settings.repeatItemLabels,
                    settings.totalRowLabel, printableWidth, settings.maxAxisLeaves);
            return new Sized(layout, text, widestBoldValue);
        }

        @Override
        public float leafWidth(AxisNode columnLeaf, PivotMeasure measure) {
            // Measured even when overridden: measuring needs it to spot values that wrap.
            float widest = widestValueWidth(columnLeaf, measure);
            Float override = settings.columnWidthOverrides.get(columnLeaf.getPath());
            if (override != null) {
                return override;
            }
            // Preferred widths assume the nominal font, so they shrink with it.
            float required = measure.getPreferredWidth() * text.fontScale();
            required = Math.max(required, measureLabelWidth(measure));
            required = Math.max(required, widest);
            return clampColumnWidth(required);
        }

        @Override
        public float headerLabelWidth(String label, int level) {
            PivotStyle style = settings.theme.resolveColumnHeader(level);
            return text.textWidth(label, FontStyle.BOLD, text.fontSize(style)) + PivotTextMetrics.CELL_SLACK;
        }

        @Override
        public float headerMinWidth(String label, int level) {
            float fontSize = text.fontSize(settings.theme.resolveColumnHeader(level));
            float widest = 0f;
            for (String word : label == null ? new String[0] : label.split("\\s+")) {
                widest = Math.max(widest, text.textWidth(word, FontStyle.BOLD, fontSize));
            }
            return widest + PivotTextMetrics.CELL_SLACK;
        }

        @Override
        public float maxColumnWidth() {
            return settings.maxColumnWidth;
        }

        @Override
        public float rowHeaderWidth(PivotField field, int level, List<String> values) {
            float fontSize = text.fontSize(settings.theme.resolveRowHeader(level));
            float widest = text.textWidth(field.getLabel(), FontStyle.BOLD, fontSize) + PivotTextMetrics.CELL_SLACK;
            // Wide enough for the label as reprinted at the top of a page, so it never wraps there.
            for (String value : values) {
                widest = Math.max(widest, text.textWidth(value + settings.continuedLabelSuffix, FontStyle.BOLD,
                        fontSize) + PivotTextMetrics.CELL_SLACK);
            }
            if (level == 0 && settings.totalRowLabel != null) {
                widest = Math.max(widest, text.textWidth(settings.totalRowLabel, FontStyle.BOLD, fontSize)
                        + PivotTextMetrics.CELL_SLACK);
            }
            return Math.max(widest, settings.minRowHeaderWidth * text.fontScale());
        }

        private float measureLabelWidth(PivotMeasure measure) {
            PivotStyle style = settings.theme.resolveColumnHeader(settings.model.getSchema().getColumnFieldCount());
            return text.textWidth(measure.getLabel(), FontStyle.BOLD, text.fontSize(style))
                    + PivotTextMetrics.CELL_SLACK;
        }

        private float widestValueWidth(AxisNode columnLeaf, PivotMeasure measure) {
            float fontSize = text.fontSize(settings.theme.resolveDataCell(measure.getId(), 0, false, false, null));
            String placeholder = settings.notAvailablePlaceholder;
            String widestText = placeholder;
            float widest = text.textWidth(placeholder, FontStyle.REGULAR, fontSize);
            List<PivotRecord> records = recordsByColumn.get(columnLeaf.getPath());
            if (records != null) {
                for (PivotRecord record : records) {
                    String value = record.getMeasure(measure.getId()).format(measure.getFormatter(), placeholder);
                    float width = text.textWidth(value, FontStyle.REGULAR, fontSize);
                    if (width > widest) {
                        widest = width;
                        widestText = value;
                    }
                }
            }
            // A flagged cell may be styled bold, which is wider; record that width
            // so that measuring can tell whether any value in the column may wrap.
            Map<String, Float> byMeasure = widestBoldValue.get(columnLeaf);
            if (byMeasure == null) {
                byMeasure = new HashMap<String, Float>();
                widestBoldValue.put(columnLeaf, byMeasure);
            }
            byMeasure.put(measure.getId(), Math.max(widest, text.textWidth(widestText, FontStyle.BOLD, fontSize)));
            return widest + PivotTextMetrics.CELL_SLACK;
        }

        /**
         * The floor is not cosmetic. A cell narrower than roughly one glyph
         * makes Paragraph skip its mid word split, and the text then overflows
         * the cell silently, so the minimum stays above that threshold.
         */
        private float clampColumnWidth(float width) {
            float glyphFloor = text.textWidth("00", FontStyle.REGULAR,
                    PivotTextMetrics.BASE_FONT_SIZE * text.fontScale()) + PivotTextMetrics.CELL_SLACK;
            float floor = Math.max(settings.minColumnWidth * text.fontScale(), glyphFloor);
            return Math.min(Math.max(width, floor), Math.max(settings.maxColumnWidth, floor));
        }
    }
}
