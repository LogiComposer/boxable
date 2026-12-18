package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import be.quodlibet.boxable.pivot.layout.PivotAxis;
import be.quodlibet.boxable.pivot.layout.RowModel;

public class RowModelTest {

    private static final List<PivotField> FIELDS = Arrays.asList(PivotField.of("region", "Region"),
            PivotField.of("status", "Status"), PivotField.of("channel", "Channel"));

    private static final RowModel.RowHeaderMetrics FIXED = new RowModel.RowHeaderMetrics() {
        @Override
        public float rowHeaderWidth(PivotField field, int level, List<String> values) {
            return 50f;
        }
    };

    /** East: Open x {Direct, Online}, Shut x {Direct}; West: Open x {Direct}. */
    private static RowModel model(boolean repeatItemLabels) {
        Set<List<String>> paths = new LinkedHashSet<List<String>>();
        paths.add(Arrays.asList("East", "Open", "Direct"));
        paths.add(Arrays.asList("East", "Open", "Online"));
        paths.add(Arrays.asList("East", "Shut", "Direct"));
        paths.add(Arrays.asList("West", "Open", "Direct"));
        return RowModel.build(PivotAxis.build(FIELDS, paths, Density.SPARSE), FIXED, repeatItemLabels, "Total");
    }

    @Test
    public void aRowEndsItsGroupWhereTheNextRowLeavesIt() {
        List<RowModel.RowEntry> rows = model(false).getRows();

        RowModel.RowEntry eastOpenDirect = rows.get(0);
        assertFalse("East continues", eastOpenDirect.endsGroup(0));
        assertFalse("East/Open continues", eastOpenDirect.endsGroup(1));
        assertTrue("the deepest level is one row per group", eastOpenDirect.endsGroup(2));

        RowModel.RowEntry eastOpenOnline = rows.get(1);
        assertFalse("East continues into Shut", eastOpenOnline.endsGroup(0));
        assertTrue("East/Open ends here", eastOpenOnline.endsGroup(1));

        RowModel.RowEntry eastShutDirect = rows.get(2);
        assertTrue("East ends before West", eastShutDirect.endsGroup(0));
        assertTrue(eastShutDirect.endsGroup(1));
    }

    @Test
    public void theLastDataRowAndTheTotalRowEndEveryGroup() {
        List<RowModel.RowEntry> rows = model(false).getRows();
        assertEquals(5, rows.size());
        for (int level = 0; level < 3; level++) {
            assertTrue(rows.get(3).endsGroup(level));
            assertTrue(rows.get(4).endsGroup(level));
        }
    }

    /** Groups are a property of the data, so repeating every label does not change them. */
    @Test
    public void groupEndsDoNotDependOnRepeatedLabels() {
        List<RowModel.RowEntry> merged = model(false).getRows();
        List<RowModel.RowEntry> repeated = model(true).getRows();
        for (int i = 0; i < merged.size(); i++) {
            for (int level = 0; level < 3; level++) {
                assertEquals(merged.get(i).endsGroup(level), repeated.get(i).endsGroup(level));
            }
        }
    }
}
