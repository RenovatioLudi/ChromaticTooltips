package gtnhqol.chromatictooltips.core.enricher;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.EnchantmentData;
import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;
import gtnhqol.chromatictooltips.core.component.EnchantmentComponent;

/** Enchantments with their icons, grouped by what they go on (enricher/EnchantmentEnricher). */
public class EnchantmentEnricher implements TooltipRegistry.Enricher {

    @Override
    public String sectionId() {
        return "enchantments";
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
        if (!context.getTarget().isItem()) {
            return null;
        }

        final List<EnchantmentData> enchantments = new ArrayList<>(context.getTarget().enchantments());
        enchantments.sort(Comparator.comparing(EnchantmentData::type));

        final TooltipLines lines = new TooltipLines();

        for (EnchantmentData enchantment : enchantments) {
            lines.line(
                new EnchantmentComponent(
                    "enchantments/" + enchantment.type().icon + ".png",
                    TextUtil.applyBaseColorIfAbsent(enchantment.name(), enchantment.type().color),
                    Config.enchantmentHint.isEnabled() ? enchantment.hint() : List.of()));
        }

        return lines;
    }
}
