package gtnhqol.chromatictooltips.core.enricher;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;
import gtnhqol.chromatictooltips.core.component.TextComponent;

/** The keys that act on the hovered thing, while Alt is held (enricher/HotkeyEnricher). */
public class HotkeyEnricher implements TooltipRegistry.Enricher {

    private static final Comparator<String> SHORTER_FIRST = Comparator.comparingInt(String::length)
        .thenComparing(Comparator.naturalOrder());

    @Override
    public String sectionId() {
        return "hotkeys";
    }

    @Override
    public EnricherPlace place() {
        return EnricherPlace.BODY;
    }

    @Override
    public EnumSet<TooltipModifier> mode() {
        return EnumSet.of(TooltipModifier.ALT);
    }

    @Override
    public TooltipLines build(TooltipContext context) {
        if (!Config.hotkeys.isEnabled()) {
            return null;
        }

        final Map<String, String> hotkeys = new HashMap<>();
        for (var listener : TooltipRegistry.hotkeyListeners) {
            listener.accept(context.getTarget(), hotkeys);
        }
        hotkeys.remove(null);
        hotkeys.remove("");

        if (hotkeys.isEmpty()) {
            return null;
        }

        return new TooltipLines(new TextComponent(list(hotkeys)));
    }

    /** One line per action, its keys joined. */
    private static List<String> list(Map<String, String> hotkeys) {
        final Map<String, List<String>> keysByMessage = new HashMap<>();

        hotkeys.forEach((key, message) -> keysByMessage.computeIfAbsent(message, m -> new ArrayList<>()).add(key));
        keysByMessage.values().forEach(keys -> keys.sort(SHORTER_FIRST));

        return keysByMessage.entrySet()
            .stream()
            .sorted((a, b) -> SHORTER_FIRST.compare(String.join("/", a.getValue()), String.join("/", b.getValue())))
            .map(
                entry -> TextUtil.translate(
                    "enricher.hotkeys.keybind.entry",
                    String.join(TextUtil.translate("enricher.hotkeys.keybind.keys"), entry.getValue()),
                    entry.getKey()))
            .toList();
    }
}
