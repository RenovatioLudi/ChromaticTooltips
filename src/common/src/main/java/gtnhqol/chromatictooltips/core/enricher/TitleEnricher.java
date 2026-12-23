package gtnhqol.chromatictooltips.core.enricher;

import java.util.EnumSet;
import java.util.List;

import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipFontContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;
import gtnhqol.chromatictooltips.core.TooltipTarget;
import gtnhqol.chromatictooltips.core.component.ITooltipComponent;
import gtnhqol.chromatictooltips.core.component.TextComponent;

/** The title section: the name, with the id at the right edge (enricher/TitleEnricher). */
public class TitleEnricher implements TooltipRegistry.Enricher {

    protected static class StackTitleComponent extends TextComponent {

        protected final ITooltipComponent identifier;

        public StackTitleComponent(String title, ITooltipComponent identifier) {
            super(title);
            this.identifier = identifier;
        }

        @Override
        public int getWidth() {
            int width = super.getWidth();

            if (this.identifier.getWidth() > 0) {
                width += TooltipFontContext.getStringWidth(" ") + this.identifier.getWidth();
            }

            return width;
        }

        @Override
        public ITooltipComponent[] paginate(TooltipContext context, int maxWidth, int maxHeight) {
            return new ITooltipComponent[] { this };
        }

        @Override
        public void draw(int x, int y, int availableWidth, TooltipContext context) {
            final int identifierWidth = this.identifier.getWidth();
            super.draw(x, y, availableWidth, context);
            this.identifier.draw(x + availableWidth - identifierWidth, y, identifierWidth, context);
        }
    }

    @Override
    public String sectionId() {
        return "title";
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
        final TooltipTarget target = context.getTarget();

        if (target.isItem() || target.isFluid()) {
            return new TooltipLines(
                new StackTitleComponent(target.displayName(), new TextComponent("§8" + target.idSuffix())));
        }

        return defaultTitle(context);
    }

    protected TooltipLines defaultTitle(TooltipContext context) {
        final List<ITooltipComponent> lines = context.getContextTooltip();

        if (lines.isEmpty()) {
            return null;
        }

        if (lines.get(0) instanceof TextComponent title) {
            String line = title.getLines().get(0);

            if (TextUtil.getColorCodeIndex(line) == TextUtil.BASE_COLOR_INDEX) {
                line = "§f" + line.replaceAll("^(?:§[0-9a-fk-or])+", "");
            }
            return new TooltipLines(line);
        }

        return new TooltipLines(lines.get(0));
    }
}
