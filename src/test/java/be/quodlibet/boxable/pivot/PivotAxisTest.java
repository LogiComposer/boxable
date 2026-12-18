package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import be.quodlibet.boxable.pivot.layout.AxisNode;
import be.quodlibet.boxable.pivot.layout.PivotAxis;

public class PivotAxisTest {

    private static final List<PivotField> ROW_FIELDS = Arrays.asList(
            PivotField.of("status", "Status"),
            PivotField.of("region", "Region"));

    private static final List<PivotField> COLUMN_FIELDS = Arrays.asList(
            PivotField.of("product", "Product"),
            PivotField.of("salesperson", "Salesperson"),
            PivotField.of("order_id", "Order"));

    /** The five Status/Region pairs the sample payload actually contains. */
    private static Set<List<String>> observedRowPaths() {
        Set<List<String>> paths = new LinkedHashSet<List<String>>();
        paths.add(Arrays.asList("Completed", "South"));
        paths.add(Arrays.asList("Pending", "West"));
        paths.add(Arrays.asList("Completed", "North"));
        paths.add(Arrays.asList("Pending", "East"));
        paths.add(Arrays.asList("Completed", "West"));
        return paths;
    }

    private static Set<List<String>> observedColumnPaths() {
        Set<List<String>> paths = new LinkedHashSet<List<String>>();
        paths.add(Arrays.asList("Laptops", "Sarah", "ORD-1010"));
        paths.add(Arrays.asList("Laptops", "Marcus", "ORD-1004"));
        paths.add(Arrays.asList("Laptops", "Sarah", "ORD-1001"));
        paths.add(Arrays.asList("Laptops", "Marcus", "ORD-1008"));
        paths.add(Arrays.asList("Monitors", "Sarah", "ORD-1005"));
        paths.add(Arrays.asList("Accessories", "Elena", "ORD-1009"));
        paths.add(Arrays.asList("Accessories", "Elena", "ORD-1006"));
        paths.add(Arrays.asList("Monitors", "Sarah", "ORD-1007"));
        paths.add(Arrays.asList("Monitors", "Marcus", "ORD-1002"));
        paths.add(Arrays.asList("Accessories", "Elena", "ORD-1003"));
        return paths;
    }

    private static List<List<String>> pathsOf(PivotAxis axis) {
        List<List<String>> paths = new ArrayList<List<String>>();
        for (AxisNode leaf : axis.getLeaves()) {
            paths.add(leaf.getPath());
        }
        return paths;
    }

    @Test
    public void denseRowAxisExpandsFiveObservedPairsToEveryCombination() {
        PivotAxis axis = PivotAxis.build(ROW_FIELDS, observedRowPaths(), Density.DENSE);

        assertEquals("2 statuses x 4 regions", 8, axis.getLeafCount());
        assertEquals(Arrays.asList(
                Arrays.asList("Completed", "East"),
                Arrays.asList("Completed", "North"),
                Arrays.asList("Completed", "South"),
                Arrays.asList("Completed", "West"),
                Arrays.asList("Pending", "East"),
                Arrays.asList("Pending", "North"),
                Arrays.asList("Pending", "South"),
                Arrays.asList("Pending", "West")),
                pathsOf(axis));
    }

    @Test
    public void sparseRowAxisKeepsOnlyObservedPairs() {
        PivotAxis axis = PivotAxis.build(ROW_FIELDS, observedRowPaths(), Density.SPARSE);

        assertEquals(5, axis.getLeafCount());
    }

    @Test
    public void sparseColumnAxisRebuildsTheObservedHierarchy() {
        PivotAxis axis = PivotAxis.build(COLUMN_FIELDS, observedColumnPaths(), Density.SPARSE);

        assertEquals(3, axis.getDepth());
        assertEquals(10, axis.getLeafCount());
        assertEquals("Accessories, Laptops, Monitors", 3, axis.getNodesAtLevel(0).size());
        assertEquals("Elena, Marcus, Sarah, Marcus, Sarah", 5, axis.getNodesAtLevel(1).size());
        assertEquals(10, axis.getNodesAtLevel(2).size());
    }

    @Test
    public void nodeSpanIsTheNumberOfLeavesBeneathIt() {
        PivotAxis axis = PivotAxis.build(COLUMN_FIELDS, observedColumnPaths(), Density.SPARSE);
        List<AxisNode> products = axis.getNodesAtLevel(0);

        assertEquals("Accessories", products.get(0).getValue());
        assertEquals(3, products.get(0).getLeafCount());
        assertEquals(0, products.get(0).getLeafIndex());

        assertEquals("Laptops", products.get(1).getValue());
        assertEquals(4, products.get(1).getLeafCount());
        assertEquals(3, products.get(1).getLeafIndex());

        assertEquals("Monitors", products.get(2).getValue());
        assertEquals(3, products.get(2).getLeafCount());
        assertEquals(7, products.get(2).getLeafIndex());
    }

    @Test
    public void spansAtEveryLevelSumToTheLeafCount() {
        PivotAxis axis = PivotAxis.build(COLUMN_FIELDS, observedColumnPaths(), Density.SPARSE);

        for (int level = 0; level < axis.getDepth(); level++) {
            int total = 0;
            for (AxisNode node : axis.getNodesAtLevel(level)) {
                total += node.getLeafCount();
            }
            assertEquals("level " + level + " must cover every leaf", axis.getLeafCount(), total);
        }
    }

    @Test
    public void aCustomComparatorOverridesLexicographicOrder() {
        List<PivotField> fields = Arrays.asList(
                PivotField.of("status", "Status").orderedBy(Arrays.asList("Pending", "Completed")),
                PivotField.of("region", "Region").orderedBy(Arrays.asList("North", "South", "East", "West")));

        PivotAxis axis = PivotAxis.build(fields, observedRowPaths(), Density.DENSE);

        assertEquals(Arrays.asList("Pending", "North"), axis.getLeaves().get(0).getPath());
        assertEquals(Arrays.asList("Pending", "West"), axis.getLeaves().get(3).getPath());
        assertEquals(Arrays.asList("Completed", "North"), axis.getLeaves().get(4).getPath());
    }

    @Test
    public void orderingIsStableRegardlessOfPayloadOrder() {
        Set<List<String>> shuffled = new LinkedHashSet<List<String>>();
        shuffled.add(Arrays.asList("Pending", "West"));
        shuffled.add(Arrays.asList("Completed", "North"));
        shuffled.add(Arrays.asList("Completed", "South"));
        shuffled.add(Arrays.asList("Pending", "East"));
        shuffled.add(Arrays.asList("Completed", "West"));

        assertEquals(pathsOf(PivotAxis.build(ROW_FIELDS, observedRowPaths(), Density.DENSE)),
                pathsOf(PivotAxis.build(ROW_FIELDS, shuffled, Density.DENSE)));
    }
}
