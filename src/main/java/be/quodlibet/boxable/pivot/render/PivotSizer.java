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

/** Sizes columns from their content and builds the layout, shrinking the font if needed. */
final class PivotSizer {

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

    /** A built layout with the text scale it was sized at. */
    static final class Sized {

        final PivotLayout layout;
        final PivotTextMetrics text;
        private final Map<AxisNode, Map<String, Float>> widestBoldValue;

        Sized(PivotLayout layout, PivotTextMetrics text, Map<AxisNode, Map<String, Float>> widestBoldValue) {
            this.layout = layout;
            this.text = text;
            this.widestBoldValue = widestBoldValue;
        }

        /** Widest bold value in the column; unknown counts as unbounded. */
        float widestValue(ColumnModel.LeafColumn column) {
            Map<String, Float> byMeasure = widestBoldValue.get(column.getColumnLeaf());
            Float width = byMeasure == null ? null : byMeasure.get(column.getMeasure().getId());
            return width == null ? Float.MAX_VALUE / 4f : width;
        }
    }

    /** Width the pivot needs as a single table. */
    float unsplitWidth() {
        return new Attempt(1f).build(Float.MAX_VALUE / 4f).layout.getUnsplitWidth();
    }

    /** Builds the layout, shrinking the font down to the minimum; then throws the first error. */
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
            // Measured even when overridden, to detect wrapping values.
            float widest = widestValueWidth(columnLeaf, measure);
            Float override = settings.columnWidthOverrides.get(columnLeaf.getPath());
            if (override != null) {
                return override;
            }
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
            // Includes the continued suffix so the label never wraps.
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
            // Flagged cells may be bold, so record the bold width too.
            Map<String, Float> byMeasure = widestBoldValue.get(columnLeaf);
            if (byMeasure == null) {
                byMeasure = new HashMap<String, Float>();
                widestBoldValue.put(columnLeaf, byMeasure);
            }
            byMeasure.put(measure.getId(), Math.max(widest, text.textWidth(widestText, FontStyle.BOLD, fontSize)));
            return widest + PivotTextMetrics.CELL_SLACK;
        }

        /** Keeps width above one glyph; narrower cells make Paragraph overflow silently. */
        private float clampColumnWidth(float width) {
            float glyphFloor = text.textWidth("00", FontStyle.REGULAR,
                    PivotTextMetrics.BASE_FONT_SIZE * text.fontScale()) + PivotTextMetrics.CELL_SLACK;
            float floor = Math.max(settings.minColumnWidth * text.fontScale(), glyphFloor);
            return Math.min(Math.max(width, floor), Math.max(settings.maxColumnWidth, floor));
        }
    }
}
