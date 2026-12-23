package gtnhqol.chromatictooltips.client;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import gtnhqol.chromatictooltips.core.TooltipFontContext;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;

/**
 * Converts between the game's styled text and the legacy strings the layout code works on ({@code §x} codes,
 * {@code §#rrggbb} for colors that have no code).
 */
public final class LegacyText {

    private static final String CODES = "0123456789abcdefklmnor";
    private static final int CACHE_SIZE = 1024;
    private static final Pattern RESET = Pattern.compile("§[rR]");

    private static final Map<String, Component> CACHE = new LinkedHashMap<>(64, 0.75f, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Component> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    private LegacyText() {}

    /** Null when the text uses a font other than the default one, which a legacy string cannot say. */
    public static String fromSequence(FormattedCharSequence sequence) {
        final Writer writer = new Writer();
        final boolean[] special = { false };

        sequence.accept((index, style, codePoint) -> {
            if (!isDefaultFont(style)) {
                special[0] = true;
                return false;
            }
            writer.style(style);
            writer.out.appendCodePoint(codePoint);
            return true;
        });

        return special[0] ? null : writer.out.toString();
    }

    /** Null when the text uses a font other than the default one. */
    public static String fromText(FormattedText text) {
        final Writer writer = new Writer();
        final boolean[] special = { false };

        //#if >=26.4
        text.visitWithoutResult((style, content) -> {
        //#else
        text.visit((style, content) -> {
        //#endif
            if (!isDefaultFont(style)) {
                special[0] = true;
            }
            if (!content.isEmpty()) {
                writer.style(style);
                writer.literal(style, content);
            }
            return Optional.empty();
        }, Style.EMPTY);

        return special[0] ? null : writer.out.toString();
    }

    private static boolean isDefaultFont(Style style) {
        return style.getFont().equals(Style.EMPTY.getFont());
    }

    private static final class Writer {

        final StringBuilder out = new StringBuilder();
        private String codes = "";
        /** The last text had codes of its own, which the game drops at the end of it. */
        private boolean dirty = false;

        /** Text that may hold codes: they apply on top of the style, and §r goes back to it. */
        void literal(Style style, String content) {
            if (content.indexOf('§') < 0) {
                this.out.append(content);
                return;
            }

            final String reset = Matcher.quoteReplacement("§r" + codesOf(style));
            this.out.append(RESET.matcher(content).replaceAll(reset));
            this.dirty = true;
        }

        void style(Style style) {
            final String next = codesOf(style);

            if (this.dirty) {
                this.out.append("§r").append(next);
                this.codes = next;
                this.dirty = false;
            } else if (!next.equals(this.codes)) {
                // Without a color code the previous color and formats have to be cleared first.
                if (style.getColor() == null && !this.codes.isEmpty()) {
                    this.out.append("§r");
                }
                this.out.append(next);
                this.codes = next;
            }
        }
    }

    /** The color first: a color code clears the formats before it. */
    private static String codesOf(Style style) {
        final StringBuilder codes = new StringBuilder();
        final TextColor color = style.getColor();

        if (color != null) {
            final int rgb = color.getValue() & 0xFFFFFF;
            int index = 0;

            while (index < 16 && TooltipFontContext.VANILLA_COLORS[index] != rgb) {
                index++;
            }

            if (index < 16) {
                codes.append('§').append(CODES.charAt(index));
            } else {
                codes.append("§#").append(String.format("%06x", rgb));
            }
        }

        if (style.isObfuscated()) codes.append("§k");
        if (style.isBold()) codes.append("§l");
        if (style.isStrikethrough()) codes.append("§m");
        if (style.isUnderlined()) codes.append("§n");
        if (style.isItalic()) codes.append("§o");

        return codes.toString();
    }

    public static Component component(String legacy) {
        synchronized (CACHE) {
            return CACHE.computeIfAbsent(legacy, text -> parse(text, TooltipFontContext.VANILLA_COLORS, false));
        }
    }

    /**
     * colors: the 32 entry table (16 colors, then their shadows). shadow picks the shadow colors, for drawing a
     * shadow by hand when a style changed them.
     */
    public static Component parse(String legacy, int[] colors, boolean shadow) {
        final MutableComponent result = Component.empty();
        final StringBuilder run = new StringBuilder();
        Style style = Style.EMPTY;
        int i = 0;

        while (i < legacy.length()) {
            final char c = legacy.charAt(i);

            if (c != '§' || i + 1 >= legacy.length()) {
                run.append(c);
                i++;
                continue;
            }

            if (run.length() > 0) {
                result.append(Component.literal(run.toString()).withStyle(style));
                run.setLength(0);
            }

            final char code = Character.toLowerCase(legacy.charAt(i + 1));

            if (code == '#' && isHex(legacy, i + 2)) {
                final int rgb = Integer.parseInt(legacy.substring(i + 2, i + 8), 16);
                style = Style.EMPTY.withColor(shadow ? (rgb & 0xFCFCFC) >> 2 : rgb);
                i += 8;
                continue;
            }

            int index = CODES.indexOf(code);
            // 1.7.10 draws an unknown code as white.
            if (index < 0) index = 15;

            style = switch (index) {
                case 16 -> style.withObfuscated(true);
                case 17 -> style.withBold(true);
                case 18 -> style.withStrikethrough(true);
                case 19 -> style.withUnderlined(true);
                case 20 -> style.withItalic(true);
                case 21 -> Style.EMPTY;
                default -> Style.EMPTY.withColor(colors[shadow ? index + 16 : index]);
            };
            i += 2;
        }

        if (run.length() > 0) {
            result.append(Component.literal(run.toString()).withStyle(style));
        }

        return result;
    }

    private static boolean isHex(String text, int from) {
        if (from + 6 > text.length()) return false;

        for (int i = from; i < from + 6; i++) {
            if (Character.digit(text.charAt(i), 16) < 0) return false;
        }
        return true;
    }
}
