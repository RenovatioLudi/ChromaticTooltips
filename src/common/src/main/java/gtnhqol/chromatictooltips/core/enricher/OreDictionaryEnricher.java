package gtnhqol.chromatictooltips.core.enricher;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;

/** The names recipes accept the item under, which are its tags now (enricher/OreDictionaryEnricher). */
public class OreDictionaryEnricher implements TooltipRegistry.Enricher {

    @Override
    public String sectionId() {
        return "oreDictionary";
    }

    @Override
    public EnricherPlace place() {
        return EnricherPlace.BODY;
    }

    @Override
    public EnumSet<TooltipModifier> mode() {
        return EnumSet.of(TooltipModifier.CTRL);
    }

    @Override
    public TooltipLines build(TooltipContext context) {
        if (!context.getTarget().isItem() || !Config.oreDictionary.isEnabled()) {
            return null;
        }

        final List<String> names = context.getTarget().tagNames();

        if (names.isEmpty()) {
            return null;
        }

        final List<String> lines = new ArrayList<>(names.size() + 1);
        lines.add(TextUtil.translate("enricher.oreDictionary.title"));
        for (String name : names) {
            lines.add(TextUtil.translate("enricher.oreDictionary.entry", name));
        }

        return new TooltipLines(lines);
    }
}
