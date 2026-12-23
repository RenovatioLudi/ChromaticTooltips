package gtnhqol.chromatictooltips.core.enricher;

import java.util.EnumSet;

import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;

/** The lines the item itself adds (enricher/ItemInfoEnricher). */
public class ItemInfoEnricher implements TooltipRegistry.Enricher {

    @Override
    public String sectionId() {
        return "itemInfo";
    }

    @Override
    public EnricherPlace place() {
        return EnricherPlace.BODY;
    }

    @Override
    public EnumSet<TooltipModifier> mode() {
        return EnumSet.of(TooltipModifier.NONE, TooltipModifier.SHIFT);
    }

    @Override
    public TooltipLines build(TooltipContext context) {
        if (!context.getTarget().isItem()) {
            return null;
        }

        return new TooltipLines(context.getTarget().informationLines());
    }
}
