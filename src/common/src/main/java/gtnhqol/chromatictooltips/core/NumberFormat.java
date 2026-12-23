package gtnhqol.chromatictooltips.core;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Numbers as GTNH writes them (GTNHLib NumberFormatUtil with its default settings): the system's grouping, two
 * decimals, K M B above the compact threshold, and scientific notation from a trillion.
 */
public final class NumberFormat {

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1_000);
    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);
    private static final BigDecimal BILLION = BigDecimal.valueOf(1_000_000_000);
    private static final BigDecimal TRILLION = BigDecimal.valueOf(1_000_000_000_000L);
    private static final BigDecimal QUADRILLION = BigDecimal.valueOf(1_000_000_000_000_000L);
    private static final int DECIMALS = 2;

    private NumberFormat() {}

    public static String formatNumber(long value) {
        return format(BigDecimal.valueOf(value));
    }

    public static String formatNumber(double value) {
        if (Double.isNaN(value)) return "NaN";
        if (Double.isInfinite(value)) return value > 0 ? "Infinity" : "-Infinity";
        return format(BigDecimal.valueOf(value));
    }

    /** Abbreviated from 10^threshold up. */
    public static String formatNumberCompact(long value, int threshold) {
        final BigDecimal number = BigDecimal.valueOf(value);
        final BigDecimal abs = number.abs();

        if (abs.signum() == 0) return "0";
        // As the original computes 10^threshold: anything below zero counts as zero.
        if (abs.compareTo(BigDecimal.TEN.pow(Math.max(0, Math.min(threshold, 100)))) < 0) return format(number);
        if (abs.compareTo(TRILLION) >= 0) return scientific(number);
        return abbreviate(number);
    }

    public static String formatFluidCompact(long value, int threshold) {
        return formatNumberCompact(value, threshold) + " " + (Config.useForgeFluidMillibuckets ? "mB" : "L");
    }

    private static String format(BigDecimal value) {
        final BigDecimal abs = value.abs();

        if (abs.signum() == 0) return "0";
        if (abs.compareTo(TRILLION) >= 0) return scientific(value);

        final DecimalFormat format = (DecimalFormat) DecimalFormat.getInstance(locale());
        format.setGroupingUsed(true);
        format.setMaximumFractionDigits(DECIMALS);
        format.setRoundingMode(RoundingMode.HALF_UP);
        // The game's font has no glyph for the narrow and non-breaking spaces some locales group with.
        return format.format(value).replace('\u202F', ' ').replace('\u00A0', ' ');
    }

    private static String abbreviate(BigDecimal value) {
        final BigDecimal abs = value.abs();
        final BigDecimal divisor;
        final String suffix;

        if (abs.compareTo(QUADRILLION) >= 0) {
            divisor = QUADRILLION;
            suffix = "Q";
        } else if (abs.compareTo(TRILLION) >= 0) {
            divisor = TRILLION;
            suffix = "T";
        } else if (abs.compareTo(BILLION) >= 0) {
            divisor = BILLION;
            suffix = "B";
        } else if (abs.compareTo(MILLION) >= 0) {
            divisor = MILLION;
            suffix = "M";
        } else {
            divisor = THOUSAND;
            suffix = "K";
        }

        BigDecimal rounded = value.divide(divisor, MathContext.UNLIMITED).setScale(DECIMALS, RoundingMode.HALF_UP);

        // Rounding alone never turns 999.999K into 1,000K.
        if (abs.compareTo(divisor.multiply(THOUSAND)) < 0 && rounded.abs().compareTo(THOUSAND) >= 0) {
            final BigDecimal max = THOUSAND.subtract(BigDecimal.ONE.scaleByPowerOfTen(-DECIMALS));
            rounded = rounded.signum() < 0 ? max.negate() : max;
        }

        return format(rounded.stripTrailingZeros()) + suffix;
    }

    private static String scientific(BigDecimal value) {
        final DecimalFormatSymbols symbols = new DecimalFormatSymbols(locale());
        symbols.setExponentSeparator("e");

        final DecimalFormat format = new DecimalFormat("0.##E0", symbols);
        format.setGroupingUsed(false);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value.round(new MathContext(DECIMALS + 1, RoundingMode.HALF_UP)));
    }

    private static Locale locale() {
        return Locale.getDefault(Locale.Category.FORMAT);
    }
}
