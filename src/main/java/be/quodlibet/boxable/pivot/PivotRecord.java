package be.quodlibet.boxable.pivot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One record from the payload: the measures at a single row/column intersection.
 * <p>
 * A {@code $columnTotal} record is the total of one column, aggregated down
 * every row, so it carries a column path and an empty row path.
 */
public final class PivotRecord {

    private final List<String> rowPath;
    private final List<String> columnPath;
    private final Map<String, PivotValue> measures;
    private final Map<String, Boolean> ppe;
    private final int count;
    private final boolean columnTotal;
    private final boolean notAvailable;

    /**
     * Paths and maps are copied, so changing them afterwards does not change
     * the record. Paths must not be {@code null} nor hold {@code null} labels;
     * a {@code null} measures or flags map means none.
     */
    public PivotRecord(List<String> rowPath, List<String> columnPath, Map<String, PivotValue> measures,
            Map<String, Boolean> ppe, int count, boolean columnTotal, boolean notAvailable) {
        this.rowPath = copyPath(rowPath, "row", columnPath);
        this.columnPath = copyPath(columnPath, "column", rowPath);
        this.measures = measures == null ? Collections.<String, PivotValue> emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<String, PivotValue>(measures));
        this.ppe = ppe == null ? Collections.<String, Boolean> emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<String, Boolean>(ppe));
        this.count = count;
        this.columnTotal = columnTotal;
        this.notAvailable = notAvailable;
    }

    private static List<String> copyPath(List<String> path, String axis, List<String> otherPath) {
        if (path == null) {
            throw new IllegalArgumentException("A pivot record's " + axis + " path must not be null (the "
                    + ("row".equals(axis) ? "column" : "row") + " path is " + otherPath + ")");
        }
        for (int i = 0; i < path.size(); i++) {
            if (path.get(i) == null) {
                throw new IllegalArgumentException("A pivot record's " + axis + " path " + path
                        + " has a null label at position " + i + "; use an empty string for a blank label");
            }
        }
        return Collections.unmodifiableList(new ArrayList<String>(path));
    }

    public List<String> getRowPath() {
        return rowPath;
    }

    public List<String> getColumnPath() {
        return columnPath;
    }

    public PivotValue getMeasure(String measureId) {
        PivotValue value = measures.get(measureId);
        return value == null ? PivotValue.notAvailable() : value;
    }

    public Map<String, PivotValue> getMeasures() {
        return measures;
    }

    public int getCount() {
        return count;
    }

    public boolean isColumnTotal() {
        return columnTotal;
    }

    public boolean isNotAvailable() {
        return notAvailable;
    }

    /**
     * Conditional formatting flags. A rule fires only when its value is
     * explicitly {@code true}; {@code false} and {@code null} both mean no.
     */
    public Map<String, Boolean> getPpe() {
        return ppe;
    }

    public boolean isPpeActive(String ruleId) {
        return Boolean.TRUE.equals(ppe.get(ruleId));
    }

    @Override
    public String toString() {
        return (columnTotal ? "$columnTotal" : rowPath.toString()) + " x " + columnPath;
    }
}
