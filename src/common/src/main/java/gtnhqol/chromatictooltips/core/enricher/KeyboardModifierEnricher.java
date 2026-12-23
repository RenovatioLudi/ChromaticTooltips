package gtnhqol.chromatictooltips.core.enricher;

import java.util.EnumSet;

import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;
import gtnhqol.chromatictooltips.core.component.KeyboardModifierComponent;

/** The [shift] [ctrl] [alt] marks (enricher/KeyboardModifierEnricher). */
public class KeyboardModifierEnricher implements TooltipRegistry.Enricher {

    @Override
    public String sectionId() {
        return "keyboard-modifier";
    }

    @Override
    public EnricherPlace place() {
        return EnricherPlace.HEADER;
    }

    @Override
    public EnumSet<TooltipModifier> mode() {
        return EnumSet.of(TooltipModifier.NONE);
    }

    @Override
    public TooltipLines build(TooltipContext context) {
        if (!Config.keyboardModifiers.isEnabled()) {
            return null;
        }

        return new TooltipLines(
            new KeyboardModifierComponent(context.getSupportedModifiers(), context.getActiveModifier()));
    }
}
