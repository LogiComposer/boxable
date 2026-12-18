package be.quodlibet.boxable.pivot;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A schema together with the records that populate it.
 * <p>
 * Each record's paths must match the schema: as many row labels as row fields
 * and as many column labels as column fields (a {@code $columnTotal} record has
 * an empty row path). Should two records name the same intersection, the later
 * one replaces the earlier, for its value, its flags and its column width
 * alike; {@link #getDuplicateRecordCount()} says how many were replaced.
 */
public final class PivotModel {

    private final PivotSchema schema;
    private final List<PivotRecord> records;
    private final List<PivotRecord> dataRecords;
    private final List<PivotRecord> totalRecords;
    private final int duplicateRecordCount;

    private PivotModel(PivotSchema schema, List<PivotRecord> records) {
        this.schema = schema;
        Map<List<Object>, PivotRecord> byIntersection = new LinkedHashMap<List<Object>, PivotRecord>(
                records.size() * 2);
        for (PivotRecord record : records) {
            byIntersection.put(Arrays.<Object> asList(record.isColumnTotal(),
                    record.isColumnTotal() ? Collections.emptyList() : record.getRowPath(),
                    record.getColumnPath()), record);
        }
        this.duplicateRecordCount = records.size() - byIntersection.size();
        this.records = Collections.unmodifiableList(new ArrayList<PivotRecord>(byIntersection.values()));
        List<PivotRecord> data = new ArrayList<PivotRecord>();
        List<PivotRecord> totals = new ArrayList<PivotRecord>();
        for (PivotRecord record : this.records) {
            if (record.isColumnTotal()) {
                totals.add(record);
            } else {
                data.add(record);
            }
        }
        this.dataRecords = Collections.unmodifiableList(data);
        this.totalRecords = Collections.unmodifiableList(totals);
    }

    public static Builder builder(PivotSchema schema) {
        return new Builder(schema);
    }

    public PivotSchema getSchema() {
        return schema;
    }

    public List<PivotRecord> getRecords() {
        return records;
    }

    /** Records at a real row/column intersection. */
    public List<PivotRecord> getDataRecords() {
        return dataRecords;
    }

    /** The {@code $columnTotal} records, one per column leaf, forming the total row. */
    public List<PivotRecord> getTotalRecords() {
        return totalRecords;
    }

    public boolean hasTotalRow() {
        return !totalRecords.isEmpty();
    }

    /** True when there is nothing to show: no data records and no totals. */
    public boolean isEmpty() {
        return records.isEmpty();
    }

    /** Records dropped because a later record named the same intersection. */
    public int getDuplicateRecordCount() {
        return duplicateRecordCount;
    }

    public static final class Builder {

        private final PivotSchema schema;
        private final List<PivotRecord> records = new ArrayList<PivotRecord>();

        private Builder(PivotSchema schema) {
            if (schema == null) {
                throw new IllegalArgumentException("A pivot model needs a schema");
            }
            this.schema = schema;
        }

        /**
         * @throws IllegalArgumentException
         *             if the record is null or its paths do not match the schema
         */
        public Builder record(PivotRecord record) {
            validate(record, records.size());
            records.add(record);
            return this;
        }

        public Builder records(List<PivotRecord> toAdd) {
            for (PivotRecord record : toAdd) {
                record(record);
            }
            return this;
        }

        private void validate(PivotRecord record, int index) {
            if (record == null) {
                throw new IllegalArgumentException("Pivot record #" + index + " is null");
            }
            int columns = schema.getColumnFieldCount();
            if (record.getColumnPath().size() != columns) {
                throw new IllegalArgumentException("Pivot record #" + index + " " + record + " has "
                        + record.getColumnPath().size() + " column labels but the schema has " + columns
                        + " column fields " + schema.getColumnFields());
            }
            int rows = schema.getRowFieldCount();
            if (!record.isColumnTotal() && record.getRowPath().size() != rows) {
                throw new IllegalArgumentException("Pivot record #" + index + " " + record + " has "
                        + record.getRowPath().size() + " row labels but the schema has " + rows
                        + " row fields " + schema.getRowFields());
            }
        }

        public PivotModel build() {
            return new PivotModel(schema, records);
        }
    }
}
