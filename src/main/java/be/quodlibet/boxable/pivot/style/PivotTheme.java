package be.quodlibet.boxable.pivot.style;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The style slots of a pivot, and the order they are layered in.
 * <p>
 * A data cell resolves as
 * {@code dataCell -> measureCell -> rowBand -> rowGroup(BAND) -> totalRow -> naCell -> ppeRule},
 * each layer overriding only the properties it sets, so a flagged cell still
 * stands out inside a colored group. A row header cell resolves as
 * {@code rowHeader -> rowHeader(level) -> rowGroup}. Header slots are keyed by
 * level, so every level of nesting can look different at any depth.
 */
public final class PivotTheme {

    private PivotStyle columnHeader = PivotStyle.create();
    private final Map<Integer, PivotStyle> columnHeaderByLevel = new LinkedHashMap<Integer, PivotStyle>();
    private PivotStyle rowHeader = PivotStyle.create();
    private final Map<Integer, PivotStyle> rowHeaderByLevel = new LinkedHashMap<Integer, PivotStyle>();
    private PivotStyle dataCell = PivotStyle.create();
    private final Map<String, PivotStyle> measureCells = new LinkedHashMap<String, PivotStyle>();
    private PivotStyle evenRow;
    private PivotStyle oddRow;
    private PivotStyle totalRow;
    private PivotStyle notAvailableCell;
    private PivotStyle caption = PivotStyle.create();
    private final Map<String, PivotStyle> ppeRules = new LinkedHashMap<String, PivotStyle>();
    private final List<RowGroupRule> rowGroupRules = new ArrayList<RowGroupRule>();

    public static PivotTheme create() {
        return new PivotTheme();
    }

    /**
     * An independent deep copy: changing this theme, or any style it holds,
     * afterwards does not change the copy. The renderer works from a copy so
     * a theme shared between reports cannot change under a render.
     */
    public PivotTheme copy() {
        PivotTheme copy = new PivotTheme();
        copy.columnHeader = copyOf(columnHeader);
        copyInto(columnHeaderByLevel, copy.columnHeaderByLevel);
        copy.rowHeader = copyOf(rowHeader);
        copyInto(rowHeaderByLevel, copy.rowHeaderByLevel);
        copy.dataCell = copyOf(dataCell);
        copyInto(measureCells, copy.measureCells);
        copy.evenRow = copyOf(evenRow);
        copy.oddRow = copyOf(oddRow);
        copy.totalRow = copyOf(totalRow);
        copy.notAvailableCell = copyOf(notAvailableCell);
        copy.caption = copyOf(caption);
        copyInto(ppeRules, copy.ppeRules);
        for (RowGroupRule rule : rowGroupRules) {
            copy.rowGroupRules.add(new RowGroupRule(rule.getFieldId(), rule.getPpeRuleId(),
                    rule.getStyle().copy(), rule.getScope()));
        }
        return copy;
    }

    private static PivotStyle copyOf(PivotStyle style) {
        return style == null ? null : style.copy();
    }

    private static <K> void copyInto(Map<K, PivotStyle> from, Map<K, PivotStyle> to) {
        for (Map.Entry<K, PivotStyle> entry : from.entrySet()) {
            to.put(entry.getKey(), copyOf(entry.getValue()));
        }
    }

    public PivotTheme columnHeader(PivotStyle style) {
        this.columnHeader = style;
        return this;
    }

    public PivotTheme columnHeader(int level, PivotStyle style) {
        columnHeaderByLevel.put(level, style);
        return this;
    }

    public PivotTheme rowHeader(PivotStyle style) {
        this.rowHeader = style;
        return this;
    }

    public PivotTheme rowHeader(int level, PivotStyle style) {
        rowHeaderByLevel.put(level, style);
        return this;
    }

    public PivotTheme dataCell(PivotStyle style) {
        this.dataCell = style;
        return this;
    }

    public PivotTheme measureCell(String measureId, PivotStyle style) {
        measureCells.put(measureId, style);
        return this;
    }

    public PivotTheme rowBands(PivotStyle even, PivotStyle odd) {
        this.evenRow = even;
        this.oddRow = odd;
        return this;
    }

    public PivotTheme totalRow(PivotStyle style) {
        this.totalRow = style;
        return this;
    }

    public PivotTheme notAvailableCell(PivotStyle style) {
        this.notAvailableCell = style;
        return this;
    }

    public PivotTheme caption(PivotStyle style) {
        this.caption = style;
        return this;
    }

    public PivotTheme ppeRule(String ruleId, PivotStyle style) {
        ppeRules.put(ruleId, style);
        return this;
    }

    /**
     * Colors a row group of the given row field when any record inside it has
     * the named {@code ppe} flag set true. Rules layer in declaration order.
     */
    public PivotTheme rowGroupRule(String fieldId, String ppeRuleId, PivotStyle style, RowGroupScope scope) {
        rowGroupRules.add(new RowGroupRule(fieldId, ppeRuleId, style, scope));
        return this;
    }

    public List<RowGroupRule> getRowGroupRules() {
        return Collections.unmodifiableList(rowGroupRules);
    }

    public Set<String> getPpeRuleIds() {
        return ppeRules.keySet();
    }

    public PivotStyle resolveColumnHeader(int level) {
        PivotStyle specific = columnHeaderByLevel.get(level);
        return specific == null ? columnHeader.copy() : specific.over(columnHeader);
    }

    public PivotStyle resolveRowHeader(int level) {
        PivotStyle specific = rowHeaderByLevel.get(level);
        return specific == null ? rowHeader.copy() : specific.over(rowHeader);
    }

    public PivotStyle resolveCaption() {
        return caption.copy();
    }

    /**
     * @param activePpeRuleIds
     *            rules whose flag is explicitly true for this record
     */
    public PivotStyle resolveDataCell(String measureId, int rowIndex, boolean isTotalRow,
            boolean isNotAvailable, Collection<String> activePpeRuleIds) {
        return resolveDataCell(measureId, rowIndex, isTotalRow, isNotAvailable, activePpeRuleIds, null);
    }

    /**
     * @param groupBands
     *            styles of the {@link RowGroupScope#BAND} row group rules this
     *            row matches, layered over the row band and under the total
     *            row, not-available and cell flag layers
     */
    public PivotStyle resolveDataCell(String measureId, int rowIndex, boolean isTotalRow,
            boolean isNotAvailable, Collection<String> activePpeRuleIds, Collection<PivotStyle> groupBands) {
        PivotStyle resolved = dataCell.copy();

        PivotStyle measureStyle = measureCells.get(measureId);
        if (measureStyle != null) {
            resolved = measureStyle.over(resolved);
        }

        PivotStyle band = rowIndex % 2 == 0 ? evenRow : oddRow;
        if (band != null && !isTotalRow) {
            resolved = band.over(resolved);
        }
        if (groupBands != null && !isTotalRow) {
            for (PivotStyle groupBand : groupBands) {
                resolved = groupBand.over(resolved);
            }
        }
        if (isTotalRow && totalRow != null) {
            resolved = totalRow.over(resolved);
        }
        if (isNotAvailable && notAvailableCell != null) {
            resolved = notAvailableCell.over(resolved);
        }
        if (activePpeRuleIds != null) {
            for (String ruleId : activePpeRuleIds) {
                PivotStyle rule = ppeRules.get(ruleId);
                if (rule != null) {
                    resolved = rule.over(resolved);
                }
            }
        }
        return resolved;
    }
}
