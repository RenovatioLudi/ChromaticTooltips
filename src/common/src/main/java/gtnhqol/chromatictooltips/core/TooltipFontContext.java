package gtnhqol.chromatictooltips.core;

import java.util.Arrays;
import java.util.List;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import gtnhqol.chromatictooltips.core.color.ColorValue;
import gtnhqol.chromatictooltips.core.color.TooltipPalette;

/** The font settings in force while a box draws (util/TooltipFontContext). */
public class TooltipFontContext {

    /** 1.7.10's FontRenderer.colorCode: 16 colors, then their shadows. */
    public static final int[] VANILLA_COLORS = vanillaColors();

    private static int[] vanillaColors() {
        final int[] colors = new int[32];
        for (int i = 0; i < 32; i++) {
            final int bright = (i >> 3 & 1) * 85;
            int r = (i >> 2 & 1) * 170 + bright;
            int g = (i >> 1 & 1) * 170 + bright;
            int b = (i & 1) * 170 + bright;
            if (i == 6) r += 85;
            if (i >= 16) {
                r /= 4;
                g /= 4;
                b /= 4;
            }
            colors[i] = r << 16 | g << 8 | b;
        }
        return colors;
    }

    protected static class Context {

        public final int[] colors;
        public final boolean changedColors;
        public final boolean shadow;
        public final int paragraph;

        public Context(int[] base, boolean baseChanged, int[] colors, boolean[] overridden, boolean shadow,
            int paragraph) {
            this.colors = Arrays.copyOf(base, 32);
            this.shadow = shadow;
            this.paragraph = paragraph;
            boolean changed = baseChanged;

            for (int i = 0; i < colors.length; i++) {
                if (overridden[i]) {
                    this.colors[i] = colors[i];
                    changed = true;
                }
            }
            this.changedColors = changed;
        }
    }

    public static final int LINE_SPACE = 1;
    public static final int DEFAULT_SPACING = 2;

    protected static final String[] colorOrders = new String[] { "black", "dark_blue", "dark_green", "dark_aqua",
        "dark_red", "dark_purple", "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple",
        "yellow", "white" };

    protected Context previousContext = null;
    protected static Context activeContext = null;

    protected final int[] customColors = new int[32];
    protected final boolean[] overridden = new boolean[32];
    protected final ColorValue[] colorValues = new ColorValue[32];
    protected boolean dynamicColors = false;
    protected Boolean shadow = null;
    protected Integer paragraph = null;

    public TooltipFontContext(TooltipStyle formatting) {
        final TooltipStyle colorStyle = new TooltipStyle(
            formatting.getAsJsonObject("font.colors", formatting.getAsJsonObject("fontColors", new JsonObject())));

        if (formatting.containsKey("font.shadow")) {
            this.shadow = formatting.getAsBoolean("font.shadow", true);
        } else if (formatting.containsKey("fontShadow")) {
            this.shadow = formatting.getAsBoolean("fontShadow", true);
        }

        if (formatting.containsKey("font.paragraph")) {
            this.paragraph = formatting.getAsInt("font.paragraph", 6);
        } else if (formatting.containsKey("fontParagraph")) {
            this.paragraph = formatting.getAsInt("fontParagraph", 6);
        }

        for (int i = 0; i < colorOrders.length; i++) {
            final String key = colorOrders[i];

            if (colorStyle.containsKey(key)) {
                final JsonElement element = colorStyle.get(key);

                if (element.isJsonArray()) {
                    final ColorValue[] colors = colorStyle.getAsColorValues(key, null, new ColorValue[0]);

                    if (colors.length > 0) {
                        this.colorValues[i] = colors[0];
                        this.colorValues[i + 16] = colors.length == 1 ? shadowOf(colors[0]) : colors[1];
                    }
                } else if (element.isJsonPrimitive()) {
                    final ColorValue color = colorStyle.getAsColorValue(key, (ColorValue) null);

                    this.colorValues[i] = color;
                    this.colorValues[i + 16] = shadowOf(color);
                }
            }
        }

        for (int i = 0; i < this.colorValues.length; i++) {
            this.overridden[i] = this.colorValues[i] != null;
            this.dynamicColors |= this.overridden[i] && this.colorValues[i].isDynamic();
        }
    }

    protected static ColorValue shadowOf(ColorValue color) {
        return ColorValue.map(color, argb -> ((argb & 0x00FFFFFF) & 16579836) >> 2);
    }

    /** Drops any style left pushed by a tooltip that failed halfway. */
    static void reset() {
        activeContext = null;
    }

    protected static Context context() {
        if (TooltipFontContext.activeContext == null) {
            TooltipFontContext.activeContext = new Context(VANILLA_COLORS, false, new int[0], new boolean[0], true, 6);
        }
        return TooltipFontContext.activeContext;
    }

    public void pushContext(TooltipContext tooltipContext) {
        final TooltipPalette palette = tooltipContext != null && this.dynamicColors ? tooltipContext.getPalette()
            : TooltipPalette.DEFAULT;

        for (int i = 0; i < this.colorValues.length; i++) {
            if (this.overridden[i]) {
                this.customColors[i] = this.colorValues[i].resolve(palette) & 0x00FFFFFF;
            }
        }

        final Context outer = context();
        this.previousContext = outer;

        TooltipFontContext.activeContext = new Context(
            outer.colors,
            outer.changedColors,
            this.customColors,
            this.overridden,
            this.shadow == null ? outer.shadow : this.shadow,
            this.paragraph == null ? outer.paragraph : this.paragraph);
    }

    public void popContext() {
        TooltipFontContext.activeContext = this.previousContext;
    }

    /** index: 0..15, or TextUtil.RGB | value. */
    public static int getColor(int index) {
        return (index & TextUtil.RGB) != 0 ? index & 0xFFFFFF : context().colors[index];
    }

    public static int getColorShadow(int index) {
        return (index & TextUtil.RGB) != 0 ? (index & 0xFCFCFC) >> 2 : context().colors[index + 16];
    }

    public static int getParagraphSpacing() {
        return context().paragraph;
    }

    public static int getFontHeight() {
        return Env.FONT_HEIGHT + LINE_SPACE;
    }

    public static int getStringWidth(String text) {
        return Env.font.stringWidth(text);
    }

    public static List<String> listFormattedStringToWidth(String text, int maxWidth) {
        return Env.font.wrap(text, Math.max(1, maxWidth));
    }

    public static void drawString(String text, int x, int y) {
        drawString(text, x, y, 0xffffffff, context().shadow);
    }

    public static void drawString(String text, int x, int y, int color) {
        drawString(text, x, y, color, context().shadow);
    }

    public static void drawString(String text, int x, int y, int color, boolean shadow) {
        final Context current = context();
        Env.canvas.text(text, x, y, color, shadow, current.changedColors ? current.colors : null);
    }
}
