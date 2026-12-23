package gtnhqol.chromatictooltips.core.enricher;

import java.util.EnumSet;

import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;
import gtnhqol.chromatictooltips.core.TooltipTarget;

/** The mod's name at the foot, and the id with F3+H (enricher/ModInfoEnricher). */
public class ModInfoEnricher implements TooltipRegistry.Enricher {

    @Override
    public String sectionId() {
        return "modInfo";
    }

    @Override
    public EnricherPlace place() {
        return EnricherPlace.FOOTER;
    }

    @Override
    public EnumSet<TooltipModifier> mode() {
        return EnumSet.of(TooltipModifier.NONE);
    }

    @Override
    public TooltipLines build(TooltipContext context) {
        final TooltipTarget target = context.getTarget();

        if (!target.isItem() && !target.isFluid()) {
            return null;
        }

        final TooltipLines lines = new TooltipLines();

        if (Config.advancedItemTooltips.getAsBoolean()) {
            final String[] id = target.registryName().split(":", 2);
            if (id.length == 2) {
                lines.line(TextUtil.translate("enricher.modinfo.identifier", id[0], id[1]));
            }
        }

        if (Config.modInfo.isEnabled()) {
            lines.line(TextUtil.translate("enricher.modinfo.modname", target.modName()));
        }

        return lines.isEmpty() ? null : lines;
    }
}
