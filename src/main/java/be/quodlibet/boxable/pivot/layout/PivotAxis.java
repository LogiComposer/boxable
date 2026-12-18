package be.quodlibet.boxable.pivot.layout;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import be.quodlibet.boxable.pivot.Density;
import be.quodlibet.boxable.pivot.PivotField;
import be.quodlibet.boxable.pivot.PivotLimitException;

/**
 * The tree of values along one axis of the pivot.
 * <p>
 * A {@link Density#SPARSE} axis contains only the paths present in the data; a
 * {@link Density#DENSE} axis contains every combination of the values observed
 * at each level. Density is chosen per axis because the right answer depends on
 * cardinality: expanding two statuses against four regions costs three extra
 * rows, while expanding a near unique order id multiplies the width by nine.
 */
public final class PivotAxis {

    private static final Comparator<String> NATURAL = new Comparator<String>() {
        @Override
        public int compare(String left, String right) {
            return left.compareTo(right);
        }
    };

    private final List<PivotField> fields;
    private final AxisNode root;
    private final List<AxisNode> leaves;

    private PivotAxis(List<PivotField> fields, AxisNode root, List<AxisNode> leaves) {
        this.fields = Collections.unmodifiableList(fields);
        this.root = root;
        this.leaves = Collections.unmodifiableList(leaves);
    }

    /** No limit beyond what memory allows. */
    public static final int UNLIMITED = Integer.MAX_VALUE;

    public static PivotAxis build(List<PivotField> fields, Collection<List<String>> paths, Density density) {
        return build(fields, paths, density, UNLIMITED);
    }

    /**
     * @param maxLeaves
     *            the most leaves the axis may have; a dense axis is checked
     *            before its combinations are expanded
     * @throws PivotLimitException
     *             if the axis would have more leaves than that
     */
    public static PivotAxis build(List<PivotField> fields, Collection<List<String>> paths, Density density,
            int maxLeaves) {
        AxisNode root = density == Density.DENSE
                ? buildDense(fields, paths, maxLeaves)
                : buildSparse(fields, paths);

        root.sortChildren(comparators(fields));

        List<AxisNode> leaves = new ArrayList<AxisNode>();
        if (root.getChildren().isEmpty()) {
            // No data: an axis with no leaves still has a well defined depth.
            return new PivotAxis(fields, root, leaves);
        }
        root.index(0, leaves);
        if (leaves.size() > maxLeaves) {
            throw tooMany(fields, leaves.size(), maxLeaves, "distinct paths");
        }
        return new PivotAxis(fields, root, leaves);
    }

    private static PivotLimitException tooMany(List<PivotField> fields, double count, int maxLeaves, String what) {
        return new PivotLimitException("The " + fields + " axis would have " + String.format(java.util.Locale.ROOT, "%,.0f", count) + " " + what
                + ", more than the limit of " + maxLeaves + "; use a sparse axis, fewer fields, or raise maxAxisLeaves");
    }

    private static AxisNode buildSparse(List<PivotField> fields, Collection<List<String>> paths) {
        AxisNode root = AxisNode.root();
        for (List<String> path : paths) {
            AxisNode node = root;
            for (int level = 0; level < fields.size() && level < path.size(); level++) {
                node = node.childFor(path.get(level), level);
            }
        }
        return root;
    }

    private static AxisNode buildDense(List<PivotField> fields, Collection<List<String>> paths, int maxLeaves) {
        List<List<String>> valuesByLevel = new ArrayList<List<String>>();
        for (int level = 0; level < fields.size(); level++) {
            Set<String> observed = new LinkedHashSet<String>();
            for (List<String> path : paths) {
                if (level < path.size()) {
                    observed.add(path.get(level));
                }
            }
            List<String> values = new ArrayList<String>(observed);
            Collections.sort(values, comparatorFor(fields.get(level)));
            valuesByLevel.add(values);
        }

        // Every combination of the observed values: checked before expanding, since
        // three levels of 500 values would otherwise allocate 125 million nodes.
        long combinations = 1;
        for (List<String> values : valuesByLevel) {
            combinations *= values.size();
            if (combinations > maxLeaves) {
                double total = 1;
                for (List<String> all : valuesByLevel) {
                    total *= all.size();
                }
                throw tooMany(fields, total, maxLeaves, "dense combinations");
            }
        }

        AxisNode root = AxisNode.root();
        expand(root, valuesByLevel, 0);
        return root;
    }

    private static void expand(AxisNode parent, List<List<String>> valuesByLevel, int level) {
        if (level >= valuesByLevel.size()) {
            return;
        }
        for (String value : valuesByLevel.get(level)) {
            expand(parent.childFor(value, level), valuesByLevel, level + 1);
        }
    }

    private static List<Comparator<String>> comparators(List<PivotField> fields) {
        List<Comparator<String>> comparators = new ArrayList<Comparator<String>>(fields.size());
        for (PivotField field : fields) {
            comparators.add(comparatorFor(field));
        }
        return comparators;
    }

    private static Comparator<String> comparatorFor(PivotField field) {
        return field.getComparator() == null ? NATURAL : field.getComparator();
    }

    public List<PivotField> getFields() {
        return fields;
    }

    /** Number of levels, one per field. */
    public int getDepth() {
        return fields.size();
    }

    public AxisNode getRoot() {
        return root;
    }

    /** The leaves in display order; one per path on this axis. */
    public List<AxisNode> getLeaves() {
        return leaves;
    }

    public int getLeafCount() {
        return leaves.size();
    }

    /** All nodes at one level, left to right. */
    public List<AxisNode> getNodesAtLevel(int level) {
        List<AxisNode> nodes = new ArrayList<AxisNode>();
        collectLevel(root, level, nodes);
        return nodes;
    }

    private void collectLevel(AxisNode node, int level, List<AxisNode> into) {
        for (AxisNode child : node.getChildren()) {
            if (child.getLevel() == level) {
                into.add(child);
            } else {
                collectLevel(child, level, into);
            }
        }
    }
}
