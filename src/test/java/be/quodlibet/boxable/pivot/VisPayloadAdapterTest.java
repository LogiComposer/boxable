package be.quodlibet.boxable.pivot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.BeforeClass;
import org.junit.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import be.quodlibet.boxable.pivot.adapter.VisPayloadAdapter;

/**
 * The axis split is the detail this whole feature rests on, so it is pinned
 * here against the real payload.
 */
public class VisPayloadAdapterTest {

    private static Map<String, Object> payload;

    @BeforeClass
    @SuppressWarnings("unchecked")
    public static void loadPayload() throws IOException {
        InputStream in = VisPayloadAdapterTest.class.getResourceAsStream("/pivot/sales-vis-payload.json");
        try {
            payload = new ObjectMapper().readValue(in, Map.class);
        } finally {
            in.close();
        }
    }

    private static PivotSchema salesSchema() {
        return PivotSchema.builder()
                .rowField("status", "Status")
                .rowField("region", "Region")
                .columnField("product", "Product")
                .columnField("salesperson", "Salesperson")
                .columnField("order_id", "Order")
                .measure(PivotMeasure.of("units_sold", "Units", Aggregation.SUM))
                .measure(PivotMeasure.of("unit_price", "Price", Aggregation.SUM))
                .measure(PivotMeasure.of("total_revenue", "Revenue", Aggregation.SUM))
                .measure(PivotMeasure.of("calc_volume", "Volume", Aggregation.CALC))
                .measure(PivotMeasure.of("status", "Count", Aggregation.COUNT))
                .build();
    }

    @Test
    public void readsEveryRecordAndSeparatesTotals() {
        PivotModel model = VisPayloadAdapter.toModel(payload, salesSchema());

        assertEquals("payload declares available=20", 20, model.getRecords().size());
        assertEquals(10, model.getDataRecords().size());
        assertEquals(10, model.getTotalRecords().size());
        assertTrue(model.hasTotalRow());
    }

    @Test
    public void splitsGroupPathRowDimensionsFirst() {
        PivotModel model = VisPayloadAdapter.toModel(payload, salesSchema());
        PivotRecord first = model.getDataRecords().get(0);

        assertEquals(Arrays.asList("Completed", "South"), first.getRowPath());
        assertEquals(Arrays.asList("Laptops", "Sarah", "ORD-1010"), first.getColumnPath());
        assertFalse(first.isColumnTotal());
    }

    @Test
    public void totalRecordCarriesColumnPathAndNoRowPath() {
        PivotModel model = VisPayloadAdapter.toModel(payload, salesSchema());
        PivotRecord total = model.getTotalRecords().get(0);

        assertTrue(total.isColumnTotal());
        assertTrue("a column total aggregates down every row", total.getRowPath().isEmpty());
        assertEquals(Arrays.asList("Laptops", "Sarah", "ORD-1010"), total.getColumnPath());
    }

    @Test
    public void thereIsOneTotalRecordPerColumnLeaf() {
        PivotModel model = VisPayloadAdapter.toModel(payload, salesSchema());

        java.util.Set<List<String>> dataColumns = new java.util.HashSet<List<String>>();
        for (PivotRecord record : model.getDataRecords()) {
            dataColumns.add(record.getColumnPath());
        }
        java.util.Set<List<String>> totalColumns = new java.util.HashSet<List<String>>();
        for (PivotRecord record : model.getTotalRecords()) {
            totalColumns.add(record.getColumnPath());
        }

        assertEquals("totals map one-to-one onto column leaves", dataColumns, totalColumns);
    }

    @Test
    public void readsMeasuresByTheirDeclaredAggregation() {
        PivotModel model = VisPayloadAdapter.toModel(payload, salesSchema());
        PivotRecord first = model.getDataRecords().get(0);

        assertEquals(5, ((Number) first.getMeasure("units_sold").getValue()).intValue());
        assertEquals(800, ((Number) first.getMeasure("unit_price").getValue()).intValue());
        assertEquals(4000, ((Number) first.getMeasure("total_revenue").getValue()).intValue());
        assertEquals(1, ((Number) first.getMeasure("calc_volume").getValue()).intValue());
        assertEquals(1, first.getCount());
    }

    @Test
    public void totalsAreNotAvailableAndAreNeverComputed() {
        PivotModel model = VisPayloadAdapter.toModel(payload, salesSchema());
        PivotRecord total = model.getTotalRecords().get(0);

        assertTrue(total.isNotAvailable());
        for (PivotMeasure measure : salesSchema().getMeasures()) {
            PivotValue value = total.getMeasure(measure.getId());
            assertTrue("total for " + measure.getId() + " must stay unavailable", value.isNotAvailable());
            assertNull(value.getValue());
        }
    }

    @Test
    public void ppeDistinguishesTrueFromFalseAndNull() {
        PivotModel model = VisPayloadAdapter.toModel(payload, salesSchema());

        assertTrue(model.getDataRecords().get(0).isPpeActive("_75bb24a1_0"));
        assertFalse("false must not fire a rule", model.getDataRecords().get(1).isPpeActive("_75bb24a1_0"));
        assertFalse("null must not fire a rule", model.getTotalRecords().get(0).isPpeActive("_75bb24a1_0"));
        assertNull(model.getTotalRecords().get(0).getPpe().get("_75bb24a1_0"));
        assertFalse(model.getDataRecords().get(0).isPpeActive("no-such-rule"));
    }

    @Test
    public void rejectsAGroupPathThatDoesNotMatchTheSchema() {
        PivotSchema wrongArity = PivotSchema.builder()
                .rowField("status", "Status")
                .columnField("product", "Product")
                .columnField("salesperson", "Salesperson")
                .columnField("order_id", "Order")
                .measure(PivotMeasure.of("units_sold", "Units", Aggregation.SUM))
                .build();
        try {
            VisPayloadAdapter.toModel(payload, wrongArity);
            fail("expected the mismatched arity to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue("message should name the record: " + expected.getMessage(),
                    expected.getMessage().contains("Completed"));
        }
    }

    @Test
    public void rejectsAMeasureDeclaredWithTheWrongAggregation() {
        PivotSchema wrongAggregation = PivotSchema.builder()
                .rowField("status", "Status")
                .rowField("region", "Region")
                .columnField("product", "Product")
                .columnField("salesperson", "Salesperson")
                .columnField("order_id", "Order")
                .measure(PivotMeasure.of("units_sold", "Units", Aggregation.AVG))
                .build();
        try {
            VisPayloadAdapter.toModel(payload, wrongAggregation);
            fail("expected the mismatched aggregation to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue("message should name the measure: " + expected.getMessage(),
                    expected.getMessage().contains("units_sold"));
        }
    }

    @Test
    public void measureAbsentFromThePayloadIsSimplyUnavailable() {
        PivotSchema withExtraMeasure = PivotSchema.builder()
                .rowField("status", "Status")
                .rowField("region", "Region")
                .columnField("product", "Product")
                .columnField("salesperson", "Salesperson")
                .columnField("order_id", "Order")
                .measure(PivotMeasure.of("units_sold", "Units", Aggregation.SUM))
                .measure(PivotMeasure.of("margin", "Margin", Aggregation.SUM))
                .build();

        PivotModel model = VisPayloadAdapter.toModel(payload, withExtraMeasure);
        assertTrue(model.getDataRecords().get(0).getMeasure("margin").isNotAvailable());
    }
}
