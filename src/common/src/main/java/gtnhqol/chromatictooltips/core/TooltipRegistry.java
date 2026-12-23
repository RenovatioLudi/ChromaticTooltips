package gtnhqol.chromatictooltips.core;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import gtnhqol.chromatictooltips.core.component.DividerComponent;
import gtnhqol.chromatictooltips.core.component.DividerTextComponent;
import gtnhqol.chromatictooltips.core.component.ITooltipComponent;
import gtnhqol.chromatictooltips.core.component.SpaceComponent;

import com.google.gson.JsonObject;

/** Enrichers, line converters and listeners: how sections get into a tooltip, also for other mods. */
public final class TooltipRegistry {

    public interface Enricher {

        String sectionId();

        EnricherPlace place();

        EnumSet<TooltipModifier> mode();

        TooltipLines build(TooltipContext context);
    }

    public interface LineConverter {

        ITooltipComponent convert(Matcher matcher, TooltipContext context);
    }

    private static final List<Enricher> enrichers = new ArrayList<>();
    private static final List<Map.Entry<Pattern, LineConverter>> lineConverters = new ArrayList<>();
    /** May edit the list of lines before they become components. */
    public static final List<BiConsumer<TooltipTarget, List<Object>>> lineListeners = new ArrayList<>();
    /** Fills the hotkey list (key name to what it does) shown while Alt is held. */
    public static final List<BiConsumer<TooltipTarget, Map<String, String>>> hotkeyListeners = new ArrayList<>();
    /** May edit a context's sections after the enrichers ran. */
    public static final List<Consumer<TooltipContext>> contextListeners = new ArrayList<>();

    private TooltipRegistry() {}

    public static void addEnricher(Enricher enricher) {
        enrichers.add(enricher);
    }

    public static void addEnricherAfter(String sectionId, Enricher enricher) {
        for (int i = 0; i < enrichers.size(); i++) {
            if (enrichers.get(i).sectionId().equalsIgnoreCase(sectionId)) {
                enrichers.add(i + 1, enricher);
                return;
            }
        }
        enrichers.add(enricher);
    }

    public static List<Enricher> getEnrichers() {
        return Collections.unmodifiableList(enrichers);
    }

    public static void clearEnrichers() {
        enrichers.clear();
    }

    public static void addLineConverter(Pattern regexp, LineConverter converter) {
        lineConverters.add(new AbstractMap.SimpleEntry<>(regexp, converter));
    }

    public static Map.Entry<Matcher, LineConverter> getLineConverter(String line) {
        for (Map.Entry<Pattern, LineConverter> entry : lineConverters) {
            final Pattern pattern = entry.getKey();
            if (line.length() > MAX_DIVIDER_LENGTH && (pattern == DIVIDER || pattern == DIVIDER_TEXT)) continue;
            final Matcher matcher = entry.getKey().matcher(line);
            if (matcher.matches()) {
                return new AbstractMap.SimpleEntry<>(matcher, entry.getValue());
            }
        }
        return null;
    }

    // ---- the original's three converters (converter/) ----

    private static final String CODES = "(?:§#[0-9a-f]{6}|§[0-9a-fk-or])*";
    private static final String COLOR = "§([0-9a-f]|#[0-9a-f]{6})";

    private static final Pattern MODIFIER = Pattern.compile("^§!(alt|ctrl|shift)$", Pattern.CASE_INSENSITIVE);
    // The title may not start or end with a space, so a line full of spaces cannot freeze the matcher. The second
    // branch is the blank title the original gets from three or more spaces.
    private static final Pattern DIVIDER_TEXT = Pattern.compile(
        "^(\\s*+)" + CODES + COLOR + CODES + "-{2,}(?:§r)?(?:\\s++(.+?)(?<!\\s)\\s++|\\s(?=\\s{2})(\\s)\\s++)" + CODES
            + "-{2,}(?:§r)?$",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern DIVIDER = Pattern
        .compile("^(\\s*+)" + CODES + COLOR + CODES + "-{3,}(?:§r)?$", Pattern.CASE_INSENSITIVE);
    /** Longer lines are never dividers; the patterns above recurse once per color code. */
    private static final int MAX_DIVIDER_LENGTH = 1024;

    static {
        addLineConverter(MODIFIER, (matcher, context) -> {
            context.supportModifiers(TooltipModifier.fromString(matcher.group(1)));
            return null;
        });
        addLineConverter(DIVIDER_TEXT, (matcher, context) -> {
            final int color = TextUtil.colorIndex(matcher.group(2));
            final int marginLeft = TooltipFontContext.getStringWidth(matcher.group(1));
            final TooltipStyle rendererStyle = context.getRenderer().getStyle();
            final String title = matcher.group(3) != null ? matcher.group(3) : matcher.group(4);

            if (rendererStyle.containsKey("dividerText")) {
                try {
                    return dividerText(rendererStyle.getAsStyle("dividerText"), marginLeft, color, title);
                } catch (RuntimeException | StackOverflowError e) {
                    Env.warn.accept("Ignoring the broken style 'dividerText': " + e);
                }
            }

            return dividerText(new TooltipStyle(defaultDividerText()), marginLeft, color, title);
        });
        addLineConverter(DIVIDER, (matcher, context) -> new DividerComponent(
            context.getRenderer().getSpacing("divider"),
            TooltipFontContext.getStringWidth(matcher.group(1)),
            TextUtil.colorIndex(matcher.group(2))));
    }

    private static ITooltipComponent dividerText(TooltipStyle style, int marginLeft, int color, String title) {
        return new DividerTextComponent(
            new SpaceComponent(style.getAsStyle("left")),
            new SpaceComponent(style.getAsStyle("right")),
            style.getAsInt("height", 10),
            marginLeft,
            color,
            title);
    }

    private static JsonObject defaultDividerText() {
        final JsonObject style = new JsonObject();
        style.add("left", dividerSide("marginRight"));
        style.add("right", dividerSide("marginLeft"));
        style.addProperty("height", 10);
        return style;
    }

    private static JsonObject dividerSide(String marginProperty) {
        final JsonObject decorator = new JsonObject();
        decorator.addProperty("type", "background");
        decorator.addProperty("color", "0xFFFFFFFF");
        decorator.addProperty("alignBlock", "center");
        decorator.addProperty(marginProperty, 4);
        decorator.addProperty("height", 1);

        final JsonObject side = new JsonObject();
        side.add("decorator", decorator);
        return side;
    }
}
