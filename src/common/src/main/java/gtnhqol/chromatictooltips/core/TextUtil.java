package gtnhqol.chromatictooltips.core;

import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Legacy formatted strings. Besides the sixteen color codes, "§#rrggbb" stands for an RGB color (modern text can
 * have any color) and counts as a color code everywhere.
 */
public final class TextUtil {

    public static final String BASE_COLOR = "§7";
    public static final int BASE_COLOR_INDEX = 7;
    /** Set on a color "index" that is really an RGB value. */
    public static final int RGB = 0x1000000;

    private static final Pattern COLOR_CODES_PATTERN = Pattern
        .compile("^\\s*§([0-9A-F]|#[0-9A-F]{6}).*", Pattern.CASE_INSENSITIVE);
    private static final Pattern FORMATTING = Pattern
        .compile("§(?:#[0-9A-F]{6}|[0-9A-FK-OR])", Pattern.CASE_INSENSITIVE);

    private static Predicate<String> blacklist = line -> false;

    private TextUtil() {}

    public static String applyBaseColorIfAbsent(String str, String baseColor) {
        if (!COLOR_CODES_PATTERN.matcher(str).find()) {
            return baseColor + str;
        }
        return str;
    }

    /** 0..15, or RGB | value; 15 when the string does not start with a color. */
    public static int getColorCodeIndex(String str) {
        final Matcher matcher = COLOR_CODES_PATTERN.matcher(str);
        if (matcher.matches()) {
            return colorIndex(matcher.group(1));
        }
        return 15;
    }

    public static int colorIndex(String code) {
        if (code.length() == 7) {
            return RGB | Integer.parseInt(code.substring(1), 16);
        }
        return "0123456789abcdef".indexOf(code.toLowerCase());
    }

    public static String stripFormatting(String str) {
        return FORMATTING.matcher(str).replaceAll("");
    }

    public static void reloadBlacklistPatterns() {
        blacklist = line -> false;
        for (String rule : Config.tooltipBlacklistLines) {
            try {
                final Pattern pattern = Pattern.compile(rule, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
                blacklist = blacklist.or(line -> pattern.matcher(line).find());
            } catch (Exception ignored) {}
        }
    }

    public static boolean isBlacklistedLine(String line) {
        return blacklist.test(stripFormatting(line));
    }

    public static String translate(String key, Object... params) {
        return Env.lang.apply("chromatictooltips." + key, params);
    }
}
