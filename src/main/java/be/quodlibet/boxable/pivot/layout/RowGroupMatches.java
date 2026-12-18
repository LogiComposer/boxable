package be.quodlibet.boxable.pivot.layout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import be.quodlibet.boxable.pivot.PivotRecord;

/** Row groups at one level that contain a record with the named ppe flag set. */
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

    /** Row field level; 0 is the outermost. */
    public int getLevel() {
        return level;
    }

    /** Whether this row path's group at this level was flagged. */
    public boolean matches(List<String> rowPath) {
        return rowPath.size() > level && matchingGroups.contains(rowPath.subList(0, level + 1));
    }

    public int getMatchCount() {
        return matchingGroups.size();
    }
}
