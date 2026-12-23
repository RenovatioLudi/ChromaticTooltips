package gtnhqol.chromatictooltips.core.enricher;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;
import gtnhqol.chromatictooltips.core.component.ITooltipComponent;

/** The lines the screen put around the item, or all but the title elsewhere (enricher/ContextInfoEnricher). */
public class ContextInfoEnricher implements TooltipRegistry.Enricher {

    @Override
    public String sectionId() {
        return "contextInfo";
    }

    @Override
    public EnricherPlace place() {
        return EnricherPlace.BODY;
    }

    @Override
    public EnumSet<TooltipModifier> mode() {
        return EnumSet.of(TooltipModifier.NONE);
    }

    @Override
    public TooltipLines build(TooltipContext context) {
        final List<ITooltipComponent> lines = new ArrayList<>(context.getContextTooltip());

        if (!context.getTarget().isItem() && !context.getTarget().isFluid() && !lines.isEmpty()) {
            lines.remove(0);
        }

        return new TooltipLines(lines);
    }
}
