package be.quodlibet.boxable.pivot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Declares how a payload's flat group path maps onto the two axes, and which
 * measures are rendered.
 * <p>
 * The group path packs the row dimensions first, then the column dimensions:
 * <pre>
 * ["Completed", "South", "Laptops", "Sarah", "ORD-1010"]
 *  &lt;-- row --&gt;  &lt;-------- column --------&gt;
 * </pre>
 */
public final class PivotSchema {

    private final List<PivotField> rowFields;
    private final List<PivotField> columnFields;
    private final List<PivotMeasure> measures;
    private final Density rowAxisDensity;
    private final Density columnAxisDensity;

    private PivotSchema(Builder builder) {
        if (builder.rowFields.isEmpty()) {
            throw new IllegalArgumentException("A pivot needs at least one row field");
        }
        if (builder.columnFields.isEmpty()) {
            throw new IllegalArgumentException("A pivot needs at least one column field");
        }
        if (builder.measures.isEmpty()) {
            throw new IllegalArgumentException("A pivot needs at least one measure");
        }
        Set<String> fieldIds = new HashSet<String>();
        List<PivotField> allFields = new ArrayList<PivotField>(builder.rowFields);
        allFields.addAll(builder.columnFields);
        for (PivotField field : allFields) {
            if (!fieldIds.add(field.getId())) {
                throw new IllegalArgumentException("Pivot field id '" + field.getId()
                        + "' is used more than once; row and column field ids must all differ");
            }
        }
        Set<String> measureIds = new HashSet<String>();
        for (PivotMeasure measure : builder.measures) {
            if (!measureIds.add(measure.getId())) {
                throw new IllegalArgumentException("Pivot measure id '" + measure.getId()
                        + "' is used more than once");
            }
        }
        this.rowFields = Collections.unmodifiableList(new ArrayList<PivotField>(builder.rowFields));
        this.columnFields = Collections.unmodifiableList(new ArrayList<PivotField>(builder.columnFields));
        this.measures = Collections.unmodifiableList(new ArrayList<PivotMeasure>(builder.measures));
        this.rowAxisDensity = builder.rowAxisDensity;
        this.columnAxisDensity = builder.columnAxisDensity;
    }

    public static Builder builder() {
        return new Builder();
    }

    public List<PivotField> getRowFields() {
        return rowFields;
    }

    public List<PivotField> getColumnFields() {
        return columnFields;
    }

    public List<PivotMeasure> getMeasures() {
        return measures;
    }

    public Density getRowAxisDensity() {
        return rowAxisDensity;
    }

    public Density getColumnAxisDensity() {
        return columnAxisDensity;
    }

    public int getRowFieldCount() {
        return rowFields.size();
    }

    public int getColumnFieldCount() {
        return columnFields.size();
    }

    public PivotMeasure getMeasure(String id) {
        for (PivotMeasure measure : measures) {
            if (measure.getId().equals(id)) {
                return measure;
            }
        }
        return null;
    }

    public static final class Builder {

        private final List<PivotField> rowFields = new ArrayList<PivotField>();
        private final List<PivotField> columnFields = new ArrayList<PivotField>();
        private final List<PivotMeasure> measures = new ArrayList<PivotMeasure>();
        private Density rowAxisDensity = Density.DENSE;
        private Density columnAxisDensity = Density.SPARSE;

        public Builder rowField(String id, String label) {
            return rowField(PivotField.of(id, label));
        }

        public Builder rowField(PivotField field) {
            rowFields.add(required(field, "row field"));
            return this;
        }

        public Builder columnField(String id, String label) {
            return columnField(PivotField.of(id, label));
        }

        public Builder columnField(PivotField field) {
            columnFields.add(required(field, "column field"));
            return this;
        }

        public Builder measure(PivotMeasure measure) {
            measures.add(required(measure, "measure"));
            return this;
        }

        public Builder rowAxisDensity(Density density) {
            this.rowAxisDensity = required(density, "row axis density");
            return this;
        }

        public Builder columnAxisDensity(Density density) {
            this.columnAxisDensity = required(density, "column axis density");
            return this;
        }

        private static <T> T required(T value, String what) {
            if (value == null) {
                throw new IllegalArgumentException("A pivot " + what + " must not be null");
            }
            return value;
        }

        public PivotSchema build() {
            return new PivotSchema(this);
        }
    }
}
