package gtnhqol.chromatictooltips.client;

import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipFontContext;
import gtnhqol.chromatictooltips.core.component.ITooltipComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

/** A vanilla or mod tooltip part that a legacy string cannot say, kept at its own size. */
public final class PartComponent implements ITooltipComponent {

    private final ClientTooltipComponent part;

    public PartComponent(ClientTooltipComponent part) {
        this.part = part;
    }

    /** The letters of a text line kept as a part for its font, or null. */
    String text() {
        if (this.part.getClass() != ClientTextTooltip.class) return null;

        final StringBuilder text = new StringBuilder();
        try {
            Tooltips.sequenceOf(this.part).accept((index, style, codePoint) -> {
                text.appendCodePoint(codePoint);
                return true;
            });
        } catch (ReflectiveOperationException e) {
            return null;
        }
        return text.toString();
    }

    @Override
    public int getWidth() {
        return this.part.getWidth(Minecraft.getInstance().font);
    }

    @Override
    public int getHeight() {
        //#if <=1.21.1
        return this.part.getHeight();
        //#else
        return this.part.getHeight(Minecraft.getInstance().font);
        //#endif
    }

    @Override
    public int getSpacing() {
        return TooltipFontContext.DEFAULT_SPACING;
    }

    @Override
    public void draw(int x, int y, int availableWidth, TooltipContext context) {
        McCanvas.INSTANCE.part(this.part, x, y);
    }

    /** The game makes new part objects every frame, so parts of the same kind and size count as equal. */
    @Override
    public boolean equals(Object obj) {
        return obj instanceof PartComponent other && toString().equals(other.toString());
    }

    @Override
    public int hashCode() {
        return toString().hashCode();
    }

    @Override
    public String toString() {
        return this.part.getClass().getName() + " " + getWidth() + "x" + getHeight();
    }
}
