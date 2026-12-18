package be.quodlibet.boxable.pivot.style;

/** Styles a row group when any record in it has the named ppe flag set to true. */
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

    public String getFieldId() {
        return fieldId;
    }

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
