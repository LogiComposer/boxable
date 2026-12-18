package be.quodlibet.boxable.pivot.layout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import be.quodlibet.boxable.pivot.PivotRecord;

/**
 * The row groups, at one level, that contain at least one record whose
 * {@code ppe} flag of a given name is explicitly true.
 * <p>
 * Looks at every data record, not just the columns of one panel, so a group
 * is colored the same on every panel. The total records are not considered,
 * since they belong to no row group.
 */
public final class RowGroupMatches {

    private final int level;
    private final Set<List<String>> matchingGroups = new HashSet<List<String>>();

    public RowGroupMatches(List<PivotRecord> dataRecords, String ppeRuleId, int level) {
        this.level = level;
        for (PivotRecord record : dataRecords) {
            List<String> rowPath = record.getRowPath();
            if (record.isPpeActive(ppeRuleId) && rowPath.size() > level) {
                matchingGroups.add(new ArrayList<String>(rowPath.subList(0, level + 1)));
            }
        }
    }

    /** The level of the row field this applies to; 0 is the outermost. */
    public int getLevel() {
        return level;
    }

    /** Whether the group this row path belongs to, at this level, was flagged. */
    public boolean matches(List<String> rowPath) {
        return rowPath.size() > level && matchingGroups.contains(rowPath.subList(0, level + 1));
    }

    public int getMatchCount() {
        return matchingGroups.size();
    }
}
