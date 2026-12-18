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

/** Maps a parsed VIS payload onto a {@link PivotModel}. */
public final class VisPayloadAdapter {

    public static final String COLUMN_TOTAL = "$columnTotal";

    private VisPayloadAdapter() {
    }

    /**
     * Group paths hold row values then column values; total records hold column values then the sentinel.
     *
     * @throws IllegalArgumentException if the payload does not match the schema
     */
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

    /** A missing measure is not available; a wrong aggregation throws. */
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

    /** Conditional formatting flags; only true fires a rule. */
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
