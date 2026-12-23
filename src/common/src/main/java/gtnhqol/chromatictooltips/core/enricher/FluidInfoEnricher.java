package gtnhqol.chromatictooltips.core.enricher;

import java.util.EnumSet;

import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;

/** A fluid's own lines (enricher/FluidInfoEnricher). */
public class FluidInfoEnricher implements TooltipRegistry.Enricher {

    @Override
    public String sectionId() {
        return "fluidInfo";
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
        return context.getTarget().isFluid() ? new TooltipLines(context.getTarget().informationLines()) : null;
    }
}
