package gtnhqol.chromatictooltips.core.component;

import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipFontContext;

public class ParagraphComponent extends SpaceComponent {

    public ParagraphComponent() {
        super(6);
    }

    @Override
    public ITooltipComponent[] paginate(TooltipContext context, int maxWidth, int maxHeight) {
        this.height = TooltipFontContext.getParagraphSpacing();
        return new ITooltipComponent[] { this };
    }

    @Override
    public String toString() {
        return "ParagraphTooltipComponent";
    }

}
