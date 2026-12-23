package gtnhqol.chromatictooltips.core.enricher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.ItemStats;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;
import gtnhqol.chromatictooltips.core.component.ITooltipComponent;
import gtnhqol.chromatictooltips.core.component.InlineComponent;

/** The stats as a row of icons, and as text lines (enricher/ItemStatsEnricher). */
public class ItemStatsEnricher implements TooltipRegistry.Enricher {

    private static final String SECTION_ID = "stats";
    private static final int PADDING = 4;

    private final boolean showOnlyIcons;

    public ItemStatsEnricher(boolean showOnlyIcons) {
        this.showOnlyIcons = showOnlyIcons;
    }

    @Override
    public String sectionId() {
        return SECTION_ID + (this.showOnlyIcons ? ":icons" : "");
    }

    @Override
    public EnricherPlace place() {
        return EnricherPlace.BODY;
    }

    @Override
    public EnumSet<TooltipModifier> mode() {
        return this.showOnlyIcons ? EnumSet.of(TooltipModifier.NONE)
            : EnumSet.of(TooltipModifier.NONE, TooltipModifier.SHIFT);
    }

    /** Whether the icon row is up, so the text lines can leave out what it shows. */
    private boolean shownIcons(TooltipContext context) {
        return Config.attributeModifierIcons.isEnabled() && context.getRenderer()
            .getEnricherModes(SECTION_ID + ":icons", EnumSet.of(TooltipModifier.NONE))
            .contains(context.getActiveModifier());
    }

    @Override
    public TooltipLines build(TooltipContext context) {
        if (!context.getTarget().isItem() || this.showOnlyIcons && !Config.attributeModifierIcons.isEnabled()) {
            return null;
        }

        final boolean iconsShown = !this.showOnlyIcons && shownIcons(context);
        final List<ITooltipComponent> components = new ArrayList<>();

        for (ItemStats stat : ItemStats.of(context.getTarget())) {
            if (this.showOnlyIcons && stat.hasIcon()) {
                components.add(stat.getIconComponent());
            } else if (!this.showOnlyIcons && (!iconsShown || !stat.hasIcon())) {
                components.add(stat.getTextComponent());
            }
        }

        if (this.showOnlyIcons && !components.isEmpty()) {
            return new TooltipLines(new InlineComponent(Collections.singletonList(components), PADDING, 0));
        }
        return new TooltipLines(components);
    }
}
