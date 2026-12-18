package be.quodlibet.boxable.pivot;

import java.util.Comparator;

/**
 * One dimension of the row or column axis.
 */
public final class PivotField {

    private final String id;
    private final String label;
    private Comparator<String> comparator;

    private PivotField(String id, String label) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Pivot field id must not be empty");
        }
        this.id = id;
        this.label = label == null ? id : label;
    }

    public static PivotField of(String id, String label) {
        return new PivotField(id, label);
    }

    /**
     * Orders this field's values on the axis. Without one the values sort
     * lexicographically, which is rarely what calendar or status dimensions want.
     */
    public PivotField orderedBy(Comparator<String> comparator) {
        this.comparator = comparator;
        return this;
    }

    /** Fixes the display order explicitly; values not listed sort last, lexicographically. */
    public PivotField orderedBy(final java.util.List<String> order) {
        return orderedBy(new Comparator<String>() {
            @Override
            public int compare(String left, String right) {
                int li = order.indexOf(left);
                int ri = order.indexOf(right);
                if (li < 0 && ri < 0) {
                    return left.compareTo(right);
                }
                if (li < 0) {
                    return 1;
                }
                if (ri < 0) {
                    return -1;
                }
                return Integer.compare(li, ri);
            }
        });
    }

    public String getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    /** May be {@code null}, meaning lexicographic order. */
    public Comparator<String> getComparator() {
        return comparator;
    }

    @Override
    public String toString() {
        return label;
    }
}
