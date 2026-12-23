package gtnhqol.chromatictooltips.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** config/chromatictooltips.cfg, written like the original's file: same categories, names and defaults. */
public final class ConfigFile {

    private static final class Entry {

        final String category;
        final String name;
        final String type;
        final String comment;
        final Supplier<List<String>> get;
        final Consumer<List<String>> set;

        Entry(String category, String name, String type, String comment, Supplier<List<String>> get,
            Consumer<List<String>> set) {
            this.category = category;
            this.name = name;
            this.type = type;
            this.comment = comment;
            this.get = get;
            this.set = set;
        }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();

    static {
        visibility("attributeModifierIcons", "Show attribute modifier information in tooltips.",
            () -> Config.attributeModifierIcons, v -> Config.attributeModifierIcons = v, Config.Visibility.ALWAYS);
        visibility("burnTime", "Show burn time information in tooltips.", () -> Config.burnTime,
            v -> Config.burnTime = v, Config.Visibility.ALWAYS);
        visibility("durability", "Show durability information in tooltips.", () -> Config.durability,
            v -> Config.durability = v, Config.Visibility.ALWAYS);
        visibility("enchantmentHint", "Show enchantment hint text in tooltips.", () -> Config.enchantmentHint,
            v -> Config.enchantmentHint = v, Config.Visibility.ALWAYS);
        visibility("enchantmentIcons", "Show enchantment icons in tooltips.", () -> Config.enchantmentIcons,
            v -> Config.enchantmentIcons = v, Config.Visibility.ALWAYS);
        visibility("foodEffects", "Show food effect information in tooltips.", () -> Config.foodEffects,
            v -> Config.foodEffects = v, Config.Visibility.ALWAYS);
        visibility("foodStats", "Show food information in tooltips.", () -> Config.foodStats,
            v -> Config.foodStats = v, Config.Visibility.ALWAYS);
        visibility("hotkeys", "Show hotkey tooltip information.", () -> Config.hotkeys, v -> Config.hotkeys = v,
            Config.Visibility.ALWAYS);
        visibility("itemId", "Show item/fluid id information in tooltip titles.", () -> Config.itemId,
            v -> Config.itemId = v, Config.Visibility.EXTENDED);
        visibility("keyboardModifiers", "Show keyboard modifier hints in tooltips.", () -> Config.keyboardModifiers,
            v -> Config.keyboardModifiers = v, Config.Visibility.ALWAYS);
        visibility("modInfo", "Show mod information in tooltips.", () -> Config.modInfo, v -> Config.modInfo = v,
            Config.Visibility.ALWAYS);
        visibility("oreDictionary", "Show ore dictionary information in tooltips.", () -> Config.oreDictionary,
            v -> Config.oreDictionary = v, Config.Visibility.ALWAYS);
        visibility("stackAmount", "Show stack amount information in tooltips.", () -> Config.stackAmount,
            v -> Config.stackAmount = v, Config.Visibility.ALWAYS);

        bool("general", "enabledResourcePackThemes",
            "Enable resource pack themes. This allows resource packs to define custom tooltip themes. Disabling this"
                + " will prevent the game from loading any tooltip themes defined in resource packs.",
            () -> Config.enabledResourcePackThemes, v -> Config.enabledResourcePackThemes = v, true);
        integer("general", "maxWidth", "Maximum width of tooltips in scaled pixels. 0 = no limit.",
            () -> Config.maxWidth, v -> Config.maxWidth = v, 0, 0, 10000);
        integer("general", "scaleFactor",
            "Scaling factor for tooltips. 0 = gui scale. Positive values increase the tooltip to the next scale steps,"
                + " negative values decrease it.",
            () -> Config.scaleFactor, v -> Config.scaleFactor = v, 0, -7, 7);
        ENTRIES.add(
            new Entry("general", "tooltipBlacklistLines", "S",
                "Hide tooltip lines matching these patterns. Regexp are case insensitive.",
                () -> List.of(Config.tooltipBlacklistLines),
                values -> Config.tooltipBlacklistLines = values.toArray(new String[0])));
        integer("general", "tooltipShowUpDelay", "Delay in milliseconds before showing tooltips.",
            () -> Config.tooltipShowUpDelay, v -> Config.tooltipShowUpDelay = v, 0, 0, 10000);
        bool("general", "transformDisabled", "Disabled tooltip animations.", () -> Config.transformDisabled,
            v -> Config.transformDisabled = v, false);
        bool("general", "useForgeFluidMillibuckets",
            "Show fluid amounts in mB. false shows L, as GTNH does.", () -> Config.useForgeFluidMillibuckets,
            v -> Config.useForgeFluidMillibuckets = v, true);

        integer("stackamount", "fluidCompactThreshold",
            "Threshold for compact formatting of fluid amounts (10^N).", () -> Config.fluidCompactThreshold,
            v -> Config.fluidCompactThreshold = v, 9, Integer.MIN_VALUE, Integer.MAX_VALUE);
        bool("stackamount", "hideWhenBelowMaxStackSize",
            "Hide stack amount when the stack size is below the item's max stack size.",
            () -> Config.hideWhenBelowMaxStackSize, v -> Config.hideWhenBelowMaxStackSize = v, true);
        bool("stackamount", "includeContainerInventory",
            "Include container inventory when calculating stack amounts.", () -> Config.includeContainerInventory,
            v -> Config.includeContainerInventory = v, true);
        integer("stackamount", "itemCompactThreshold",
            "Threshold for compact formatting of item stack amounts (10^N).", () -> Config.itemCompactThreshold,
            v -> Config.itemCompactThreshold = v, 6, Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    private ConfigFile() {}

    private static void visibility(String name, String comment, Supplier<Config.Visibility> get,
        Consumer<Config.Visibility> set, Config.Visibility fallback) {
        ENTRIES.add(
            new Entry("enricher", name, "S", comment + "\nPossible values: [OFF, ALWAYS, EXTENDED]",
                () -> List.of(get.get().name()), values -> {
                    Config.Visibility value = fallback;
                    for (Config.Visibility option : Config.Visibility.values()) {
                        if (option.name().equalsIgnoreCase(values.get(0))) value = option;
                    }
                    set.accept(value);
                }));
    }

    private static void bool(String category, String name, String comment, Supplier<Boolean> get,
        Consumer<Boolean> set, boolean fallback) {
        ENTRIES.add(
            new Entry(category, name, "B", comment, () -> List.of(get.get().toString()), values -> set.accept(
                values.get(0).equalsIgnoreCase("true") || !values.get(0).equalsIgnoreCase("false") && fallback)));
    }

    private static void integer(String category, String name, String comment, Supplier<Integer> get,
        Consumer<Integer> set, int fallback, int min, int max) {
        ENTRIES.add(
            new Entry(category, name, "I", comment, () -> List.of(get.get().toString()), values -> {
                int value = fallback;
                try {
                    value = Integer.parseInt(values.get(0));
                } catch (NumberFormatException ignored) {}
                set.accept(Math.max(min, Math.min(max, value)));
            }));
    }

    /** Reads the file over the defaults, then writes it when it is missing or lacks a setting. */
    public static void load(Path file) {
        final Map<String, List<String>> values = new LinkedHashMap<>();

        try {
            if (Files.exists(file)) {
                values.putAll(parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)));
            }
        } catch (IOException e) {
            Env.warn.accept("Cannot read " + file + ": " + e);
            return;
        }

        boolean complete = true;

        for (Entry entry : ENTRIES) {
            final List<String> value = values.get(entry.category + "." + entry.name);

            if (value == null) {
                complete = false;
                // A setting removed from the file goes back to its default. Lists default to empty.
                entry.set.accept(entry.name.equals("tooltipBlacklistLines") ? List.of() : List.of(""));
            } else if (entry.name.equals("tooltipBlacklistLines") || !value.isEmpty()) {
                entry.set.accept(value);
            }
        }

        if (!complete) {
            try {
                Files.createDirectories(file.getParent());
                Files.write(file, write().getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                Env.warn.accept("Cannot write " + file + ": " + e);
            }
        }
    }

    /** "category.name" to its value, or to its lines for a list. */
    static Map<String, List<String>> parse(String text) {
        final Map<String, List<String>> values = new LinkedHashMap<>();
        String category = "";
        String listKey = null;
        List<String> list = null;

        for (String raw : text.split("\r\n|\r|\n")) {
            final String line = raw.trim();

            if (list != null) {
                if (line.equals(">")) {
                    values.put(listKey, list);
                    list = null;
                } else if (!line.isEmpty()) {
                    list.add(line);
                }
            } else if (line.isEmpty() || line.startsWith("#")) {
                continue;
            } else if (line.endsWith("{")) {
                category = line.substring(0, line.length() - 1).trim();
            } else if (line.equals("}")) {
                category = "";
            } else if (line.length() > 2 && line.charAt(1) == ':') {
                final int equals = line.indexOf('=');

                if (line.endsWith("<")) {
                    listKey = category + "." + line.substring(2, line.length() - 1).trim();
                    list = new ArrayList<>();
                } else if (equals > 2) {
                    values.put(
                        category + "." + line.substring(2, equals).trim(),
                        List.of(line.substring(equals + 1).trim()));
                }
            }
        }

        return values;
    }

    static String write() {
        final StringBuilder out = new StringBuilder("# Configuration file\n\n");
        String category = null;

        for (Entry entry : ENTRIES) {
            if (!entry.category.equals(category)) {
                if (category != null) out.append("}\n\n\n");
                category = entry.category;
                out.append(category).append(" {\n");
            }

            for (String line : entry.comment.split("\n")) {
                out.append("    # ").append(line).append('\n');
            }

            if (entry.name.equals("tooltipBlacklistLines")) {
                out.append("    S:").append(entry.name).append(" <\n");
                for (String value : entry.get.get()) {
                    out.append("        ").append(value).append('\n');
                }
                out.append("     >\n\n");
            } else {
                out.append("    ").append(entry.type).append(':').append(entry.name).append('=')
                    .append(entry.get.get().get(0)).append("\n\n");
            }
        }

        return out.append("}\n").toString();
    }
}
