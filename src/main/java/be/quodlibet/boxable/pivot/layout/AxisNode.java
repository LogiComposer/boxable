package be.quodlibet.boxable.pivot.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One node of an axis tree. The root is synthetic and carries no value; every
 * other node holds the value of one field at its level.
 */
public final class AxisNode {

    private final String value;
    private final int level;
    private final AxisNode parent;
    private final List<AxisNode> children = new ArrayList<AxisNode>();
    private final Map<String, AxisNode> childIndex = new LinkedHashMap<String, AxisNode>();

    private int leafIndex = -1;
    private int leafCount;

    private AxisNode(String value, int level, AxisNode parent) {
        this.value = value;
        this.level = level;
        this.parent = parent;
    }

    static AxisNode root() {
        return new AxisNode(null, -1, null);
    }

    /** Returns the child holding this value, creating it when absent. */
    AxisNode childFor(String value, int level) {
        AxisNode child = childIndex.get(value);
        if (child == null) {
            child = new AxisNode(value, level, this);
            childIndex.put(value, child);
            children.add(child);
        }
        return child;
    }

    void sortChildren(List<Comparator<String>> comparatorsByLevel) {
        if (children.isEmpty()) {
            return;
        }
        final Comparator<String> comparator = comparatorsByLevel.get(children.get(0).level);
        Collections.sort(children, new Comparator<AxisNode>() {
            @Override
            public int compare(AxisNode left, AxisNode right) {
                return comparator.compare(left.value, right.value);
            }
        });
        for (AxisNode child : children) {
            child.sortChildren(comparatorsByLevel);
        }
    }

    /**
     * Assigns leaf positions and spans depth first, so that a node's span is
     * always the number of leaves beneath it.
     */
    int index(int nextLeafIndex, List<AxisNode> leaves) {
        if (children.isEmpty()) {
            leafIndex = nextLeafIndex;
            leafCount = 1;
            leaves.add(this);
            return nextLeafIndex + 1;
        }
        int cursor = nextLeafIndex;
        for (AxisNode child : children) {
            cursor = child.index(cursor, leaves);
        }
        leafIndex = children.get(0).leafIndex;
        leafCount = cursor - nextLeafIndex;
        return cursor;
    }

    public String getValue() {
        return value;
    }

    public int getLevel() {
        return level;
    }

    public AxisNode getParent() {
        return parent;
    }

    public List<AxisNode> getChildren() {
        return Collections.unmodifiableList(children);
    }

    public boolean isRoot() {
        return parent == null;
    }

    public boolean isLeaf() {
        return children.isEmpty();
    }

    /** Position of the first leaf beneath this node. */
    public int getLeafIndex() {
        return leafIndex;
    }

    /** Number of leaves beneath this node; the node's span across the axis. */
    public int getLeafCount() {
        return leafCount;
    }

    /** The values from the root down to this node, excluding the synthetic root. */
    public List<String> getPath() {
        List<String> path = new ArrayList<String>();
        for (AxisNode node = this; node != null && !node.isRoot(); node = node.parent) {
            path.add(node.value);
        }
        Collections.reverse(path);
        return path;
    }

    @Override
    public String toString() {
        return isRoot() ? "<root>" : value;
    }
}
