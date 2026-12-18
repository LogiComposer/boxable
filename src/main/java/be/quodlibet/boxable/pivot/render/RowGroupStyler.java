package be.quodlibet.boxable.pivot.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import be.quodlibet.boxable.pivot.PivotField;
import be.quodlibet.boxable.pivot.PivotModel;
import be.quodlibet.boxable.pivot.layout.RowGroupMatches;
import be.quodlibet.boxable.pivot.layout.RowModel;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.pivot.style.PivotTheme;
import be.quodlibet.boxable.pivot.style.RowGroupRule;
import be.quodlibet.boxable.pivot.style.RowGroupScope;

/**
 * The theme's row group rules, tied to their row field's level, with the
 * groups each one flags. Immutable once built.
 */
final class RowGroupStyler {

    private final PivotTheme theme;
    private final List<RowGroupRule> rules;
    private final List<RowGroupMatches> matches;

    RowGroupStyler(PivotModel model, PivotTheme theme) {
        this.theme = theme;
        List<PivotField> fields = model.getSchema().getRowFields();
        List<RowGroupRule> rules = new ArrayList<RowGroupRule>();
        List<RowGroupMatches> matches = new ArrayList<RowGroupMatches>();
        for (RowGroupRule rule : theme.getRowGroupRules()) {
            int level = -1;
            List<String> ids = new ArrayList<String>();
            for (int i = 0; i < fields.size(); i++) {
                ids.add(fields.get(i).getId());
                if (fields.get(i).getId().equals(rule.getFieldId())) {
                    level = i;
                }
            }
            if (level < 0) {
                throw new IllegalArgumentException("Row group rule " + rule + " names row field '"
                        + rule.getFieldId() + "', which the schema does not have; row fields are " + ids);
            }
            rules.add(rule);
            matches.add(new RowGroupMatches(model.getDataRecords(), rule.getPpeRuleId(), level));
        }
        this.rules = Collections.unmodifiableList(rules);
        this.matches = Collections.unmodifiableList(matches);
    }

    /** Styles of the band-scoped rules whose group contains this row. */
    List<PivotStyle> bandsFor(RowModel.RowEntry entry) {
        if (rules.isEmpty() || entry.isTotalRow()) {
            return Collections.emptyList();
        }
        List<PivotStyle> bands = new ArrayList<PivotStyle>(2);
        for (int r = 0; r < rules.size(); r++) {
            if (rules.get(r).getScope() == RowGroupScope.BAND && matches.get(r).matches(entry.getPath())) {
                bands.add(rules.get(r).getStyle());
            }
        }
        return bands;
    }

    /** Every band style, one per band-scoped rule: what a data cell may be layered with. */
    List<PivotStyle> allBandStyles() {
        List<PivotStyle> bands = new ArrayList<PivotStyle>();
        for (RowGroupRule rule : rules) {
            if (rule.getScope() == RowGroupScope.BAND) {
                bands.add(rule.getStyle());
            }
        }
        return bands;
    }

    /**
     * A row header cell's style: a label-scoped rule colors its own level's
     * column, a band-scoped rule colors its level and every deeper one.
     */
    PivotStyle rowHeaderStyle(RowModel.RowEntry entry, int level) {
        PivotStyle style = theme.resolveRowHeader(level);
        for (int r = 0; r < rules.size(); r++) {
            if (covers(r, entry, level)) {
                style = rules.get(r).getStyle().over(style);
            }
        }
        return style;
    }

    /** Which rules color this row header cell: part of a measuring cache key. */
    String key(RowModel.RowEntry entry, int level) {
        if (rules.isEmpty()) {
            return "";
        }
        StringBuilder key = new StringBuilder();
        for (int r = 0; r < rules.size(); r++) {
            if (covers(r, entry, level)) {
                key.append(r).append(',');
            }
        }
        return key.toString();
    }

    private boolean covers(int r, RowModel.RowEntry entry, int level) {
        int ruleLevel = matches.get(r).getLevel();
        boolean inScope = rules.get(r).getScope() == RowGroupScope.LABEL ? level == ruleLevel : level >= ruleLevel;
        return inScope && matches.get(r).matches(entry.getPath());
    }
}
