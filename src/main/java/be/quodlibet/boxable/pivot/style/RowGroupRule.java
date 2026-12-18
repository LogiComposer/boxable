package be.quodlibet.boxable.pivot.style;

/**
 * Colors a row group, at the level of one row field, when any record inside
 * the group has the named {@code ppe} flag explicitly set to {@code true}.
 * <p>
 * Nothing is aggregated: the rule only reads flags the payload already
 * carries, so a Region turns red because some cell in it was flagged, never
 * because the library summed its values.
 */
public final class RowGroupRule {

    private final String fieldId;
    private final String ppeRuleId;
    private final PivotStyle style;
    private final RowGroupScope scope;

    public RowGroupRule(String fieldId, String ppeRuleId, PivotStyle style, RowGroupScope scope) {
        if (fieldId == null || fieldId.isEmpty()) {
            throw new IllegalArgumentException("A row group rule needs the id of a row field");
        }
        if (ppeRuleId == null || ppeRuleId.isEmpty()) {
            throw new IllegalArgumentException("A row group rule needs a ppe flag name");
        }
        if (style == null) {
            throw new IllegalArgumentException("A row group rule needs a style");
        }
        this.fieldId = fieldId;
        this.ppeRuleId = ppeRuleId;
        this.style = style;
        this.scope = scope == null ? RowGroupScope.LABEL : scope;
    }

    /** The row field whose groups this rule colors, for example {@code "region"}. */
    public String getFieldId() {
        return fieldId;
    }

    /** The {@code ppe} flag that, set true on any record in a group, colors that group. */
    public String getPpeRuleId() {
        return ppeRuleId;
    }

    public PivotStyle getStyle() {
        return style;
    }

    public RowGroupScope getScope() {
        return scope;
    }

    @Override
    public String toString() {
        return fieldId + " where " + ppeRuleId + " (" + scope + ")";
    }
}
