package be.quodlibet.boxable.pivot;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Ready-made value formatters; numbers use {@link Locale#ROOT}. */
public final class Formatters {

    private Formatters() {
    }

    public static ValueFormatter text() {
        return new ValueFormatter() {
            @Override
            public String format(Object value) {
                return value == null ? "" : String.valueOf(value);
            }
        };
    }

    public static ValueFormatter integer() {
        return pattern("#,##0");
    }

    public static ValueFormatter decimal(int fractionDigits) {
        StringBuilder sb = new StringBuilder("#,##0");
        if (fractionDigits > 0) {
            sb.append('.');
            for (int i = 0; i < fractionDigits; i++) {
                sb.append('0');
            }
        }
        return pattern(sb.toString());
    }

    public static ValueFormatter currency(String pattern) {
        return pattern(pattern);
    }

    /** Formats numbers with a DecimalFormat pattern; other values use String.valueOf. */
    public static ValueFormatter pattern(final String pattern) {
        // DecimalFormat is not thread safe.
        final ThreadLocal<DecimalFormat> formats = new ThreadLocal<DecimalFormat>() {
            @Override
            protected DecimalFormat initialValue() {
                return new DecimalFormat(pattern, DecimalFormatSymbols.getInstance(Locale.ROOT));
            }
        };
        return new ValueFormatter() {
            @Override
            public String format(Object value) {
                if (value == null) {
                    return "";
                }
                if (!(value instanceof Number)) {
                    return String.valueOf(value);
                }
                return formats.get().format(((Number) value).doubleValue());
            }
        };
    }
}
