package be.quodlibet.boxable.pivot;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Ready made {@link ValueFormatter} implementations.
 * <p>
 * All numeric formatters use {@link Locale#ROOT} so that output does not vary
 * with the machine's default locale.
 */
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

    /**
     * A formatter backed by a {@link DecimalFormat} pattern. Non numeric values
     * fall back to {@link String#valueOf(Object)}.
     */
    public static ValueFormatter pattern(final String pattern) {
        // DecimalFormat is not thread safe, so each thread gets its own instance.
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
