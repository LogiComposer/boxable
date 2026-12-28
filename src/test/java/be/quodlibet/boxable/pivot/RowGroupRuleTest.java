package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.Test;

import be.quodlibet.boxable.pivot.layout.RowGroupMatches;
import be.quodlibet.boxable.pivot.style.PivotStyle;
import be.quodlibet.boxable.pivot.style.PivotTheme;
import be.quodlibet.boxable.pivot.style.RowGroupScope;

/** Row groups colored from the {@code ppe} flags of the records inside them. */
public class RowGroupRuleTest {

    private static PivotRecord record(List<String> rowPath, String flag, Boolean value, boolean total) {
        Map<String, Boolean> ppe = new HashMap<String, Boolean>();
        if (flag != null) {
            ppe.put(flag, value);
        }
        return new PivotRecord(new ArrayList<String>(rowPath), Arrays.asList("Q1"),
                new HashMap<String, PivotValue>(), ppe, 1, total, false);
    }

    private static List<PivotRecord> records() {
        return Arrays.asList(
                record(Arrays.asList("East", "Open", "Direct"), "risk", true, false),
                record(Arrays.asList("East", "Shut", "Direct"), "risk", false, false),
                record(Arrays.asList("West", "Open", "Direct"), "risk", null, false),
                record(Arrays.asList("West", "Shut", "Online"), null, null, false),
                record(Collections.<String> emptyList(), "risk", true, true));
    }

    @Test
    public void aGroupMatchesWhenAnyRecordInsideItIsFlaggedTrue() {
        RowGroupMatches regions = new RowGroupMatches(records(), "risk", 0);
        assertTrue(regions.matches(Arrays.asList("East", "Shut", "Direct")));
        assertTrue("every row of a flagged group matches", regions.matches(Arrays.asList("East", "Open", "Online")));
        assertFalse("false and null flags never match", regions.matches(Arrays.asList("West", "Open", "Direct")));
        assertEquals(1, regions.getMatchCount());
    }

    @Test
    public void aDeeperLevelMatchesOnlyTheFlaggedSubgroup() {
        RowGroupMatches statuses = new RowGroupMatches(records(), "risk", 1);
        assertTrue(statuses.matches(Arrays.asList("East", "Open", "Retail")));
        assertFalse("East/Shut was flagged false", statuses.matches(Arrays.asList("East", "Shut", "Direct")));
        assertFalse("same status under another region", statuses.matches(Arrays.asList("West", "Open", "Direct")));
    }

    @Test
    public void totalRecordsAndOtherFlagsAreIgnored() {
        assertEquals(0, new RowGroupMatches(records(), "other", 0).getMatchCount());
        assertFalse("the total row is no group", new RowGroupMatches(records(), "risk", 0)
                .matches(Collections.<String> emptyList()));
    }

    private static final Color BAND = new Color(255, 243, 176);
    private static final Color STRIPE = new Color(240, 240, 240);
    private static final Color FLAG = new Color(214, 240, 214);
    private static final Color TOTAL = new Color(255, 240, 200);

    private static PivotTheme theme() {
        return PivotTheme.create()
                .rowBands(PivotStyle.create().fillColor(Color.WHITE), PivotStyle.create().fillColor(STRIPE))
                .totalRow(PivotStyle.create().fillColor(TOTAL))
                .ppeRule("cell", PivotStyle.create().fillColor(FLAG));
    }

    @Test
    public void aGroupBandOverridesTheRowStripe() {
        PivotStyle resolved = theme().resolveDataCell("m", 1, false, false, null,
                Collections.singletonList(PivotStyle.create().fillColor(BAND)));
        assertEquals(BAND, resolved.getFillColor());
    }

    @Test
    public void aFlaggedCellStillStandsOutInsideAGroupBand() {
        PivotStyle resolved = theme().resolveDataCell("m", 1, false, false, Collections.singletonList("cell"),
                Collections.singletonList(PivotStyle.create().fillColor(BAND)));
        assertEquals(FLAG, resolved.getFillColor());
    }

    @Test
    public void theTotalRowIgnoresGroupBands() {
        PivotStyle resolved = theme().resolveDataCell("m", 1, true, false, null,
                Collections.singletonList(PivotStyle.create().fillColor(BAND)));
        assertEquals(TOTAL, resolved.getFillColor());
    }

    @Test
    public void anUnknownRowFieldIsReportedWithTheFieldsThatExist() throws IOException {
        PDDocument document = new PDDocument();
        try {
            PivotTable.builder()
                    .model(PivotLargeRowsDemoTest.model(Density.SPARSE))
                    .rowGroupRule("city", "at_risk", PivotStyle.create().fillColor(BAND), RowGroupScope.LABEL)
                    .build()
                    .renderTo(document);
            fail("expected an unknown row field to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("'city'")
                    && expected.getMessage().contains("region"));
        } finally {
            document.close();
        }
    }
}
