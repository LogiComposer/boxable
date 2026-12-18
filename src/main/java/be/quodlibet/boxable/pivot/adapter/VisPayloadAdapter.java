package be.quodlibet.boxable.pivot.adapter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import be.quodlibet.boxable.pivot.PivotMeasure;
import be.quodlibet.boxable.pivot.PivotModel;
import be.quodlibet.boxable.pivot.PivotRecord;
import be.quodlibet.boxable.pivot.PivotSchema;
import be.quodlibet.boxable.pivot.PivotValue;

/**
 * Maps a VIS style reporting payload onto a {@link PivotModel}.
 * <p>
 * The payload is taken already parsed, as nested {@link Map} and {@link List}
 * instances, so that this library needs no JSON dependency of its own; callers
 * parse with whatever their project already uses.
 * <p>
 * The group path packs both axes, row dimensions first:
 *
 * <pre>
 * ["Completed", "South", "Laptops", "Sarah", "ORD-1010"]
 *  &lt;-- row --&gt;  &lt;-------- column --------&gt;
 * </pre>
 *
 * A {@code $columnTotal} record is the total of one column and omits the row
 * prefix entirely, carrying only the column path plus the sentinel:
 *
 * <pre>
 * ["Laptops", "Sarah", "ORD-1010", "$columnTotal"]
 * </pre>
 *
 * This is a trust boundary, so a payload that does not match the schema is
 * rejected with a message naming the offending record rather than being allowed
 * to fail obscurely later during layout.
 */
public final class VisPayloadAdapter {

    public static final String COLUMN_TOTAL = "$columnTotal";

    private VisPayloadAdapter() {
    }

    public static PivotModel toModel(Map<String, Object> payload, PivotSchema schema) {
        if (payload == null) {
            throw new IllegalArgumentException("Payload must not be null");
        }
        if (schema == null) {
            throw new IllegalArgumentException("Schema must not be null");
        }
        Object rawData = payload.get("data");
        if (rawData == null) {
            throw new IllegalArgumentException("Payload has no 'data' array");
        }
        if (!(rawData instanceof List)) {
            throw new IllegalArgumentException(
                    "Payload 'data' must be an array, found " + rawData.getClass().getSimpleName());
        }

        List<?> data = (List<?>) rawData;
        PivotModel.Builder model = PivotModel.builder(schema);
        for (int i = 0; i < data.size(); i++) {
            model.record(toRecord(data.get(i), schema, "data[" + i + "]"));
        }
        return model.build();
    }

    private static PivotRecord toRecord(Object rawEntry, PivotSchema schema, String position) {
        Map<String, Object> entry = asMap(rawEntry, position);
        List<String> group = asStringList(entry.get("group"), position + ".group");

        boolean columnTotal = !group.isEmpty() && COLUMN_TOTAL.equals(group.get(group.size() - 1));
        String where = position + " " + group;

        int rowFieldCount = schema.getRowFieldCount();
        int columnFieldCount = schema.getColumnFieldCount();

        List<String> rowPath;
        List<String> columnPath;
        if (columnTotal) {
            int expected = columnFieldCount + 1;
            if (group.size() != expected) {
                throw new IllegalArgumentException("Total record " + where + " has " + group.size()
                        + " group entries but the schema declares " + columnFieldCount
                        + " column fields, so " + expected
                        + " were expected (column path plus the sentinel)");
            }
            rowPath = Collections.emptyList();
            columnPath = new ArrayList<String>(group.subList(0, group.size() - 1));
        } else {
            int expected = rowFieldCount + columnFieldCount;
            if (group.size() != expected) {
                throw new IllegalArgumentException("Record " + where + " has " + group.size()
                        + " group entries but the schema declares " + rowFieldCount + " row fields and "
                        + columnFieldCount + " column fields, so " + expected + " were expected");
            }
            rowPath = new ArrayList<String>(group.subList(0, rowFieldCount));
            columnPath = new ArrayList<String>(group.subList(rowFieldCount, group.size()));
        }

        Map<String, Object> current = asMapOrNull(entry.get("current"));
        Map<String, Object> metrics = current == null ? null : asMapOrNull(current.get("metrics"));
        boolean notAvailable = current != null
                && (isTrue(current.get("notAvailable")) || isTrue(current.get("na")));
        int count = current == null ? 0 : asInt(current.get("count"));

        return new PivotRecord(rowPath, columnPath, readMeasures(metrics, schema, where),
                readPpe(entry.get("ppe")), count, columnTotal, notAvailable);
    }

    /**
     * A measure absent from the payload is simply not available. A measure that
     * is present but carries a different aggregation than the schema declares is
     * a configuration error, and is reported as one.
     */
    private static Map<String, PivotValue> readMeasures(Map<String, Object> metrics, PivotSchema schema,
            String where) {
        Map<String, PivotValue> values = new LinkedHashMap<String, PivotValue>();
        for (PivotMeasure measure : schema.getMeasures()) {
            Object raw = metrics == null ? null : metrics.get(measure.getId());
            if (raw == null) {
                values.put(measure.getId(), PivotValue.notAvailable());
                continue;
            }
            Map<String, Object> metric = asMap(raw, where + " metric " + measure.getId());
            String key = measure.getAggregation().getJsonKey();
            if (!metric.containsKey(key)) {
                throw new IllegalArgumentException("Measure " + measure.getId() + " at " + where
                        + " is declared as " + measure.getAggregation() + " but the payload provides "
                        + metric.keySet() + " instead");
            }
            values.put(measure.getId(), PivotValue.of(metric.get(key), measure.getAggregation()));
        }
        return values;
    }

    /**
     * Conditional formatting flags. Values may be {@code true}, {@code false} or
     * {@code null}; only {@code true} fires a rule.
     */
    private static Map<String, Boolean> readPpe(Object raw) {
        Map<String, Boolean> flags = new LinkedHashMap<String, Boolean>();
        if (!(raw instanceof Map)) {
            return flags;
        }
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) raw).entrySet()) {
            Object value = entry.getValue();
            flags.put(String.valueOf(entry.getKey()), value instanceof Boolean ? (Boolean) value : null);
        }
        return flags;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object raw, String position) {
        if (!(raw instanceof Map)) {
            throw new IllegalArgumentException(position + " must be an object, found "
                    + (raw == null ? "null" : raw.getClass().getSimpleName()));
        }
        return (Map<String, Object>) raw;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMapOrNull(Object raw) {
        return raw instanceof Map ? (Map<String, Object>) raw : null;
    }

    private static List<String> asStringList(Object raw, String position) {
        if (!(raw instanceof List)) {
            throw new IllegalArgumentException(position + " must be an array, found "
                    + (raw == null ? "null" : raw.getClass().getSimpleName()));
        }
        List<?> source = (List<?>) raw;
        List<String> values = new ArrayList<String>(source.size());
        for (Object value : source) {
            values.add(value == null ? "" : String.valueOf(value));
        }
        return values;
    }

    private static boolean isTrue(Object raw) {
        return Boolean.TRUE.equals(raw);
    }

    private static int asInt(Object raw) {
        return raw instanceof Number ? ((Number) raw).intValue() : 0;
    }
}
