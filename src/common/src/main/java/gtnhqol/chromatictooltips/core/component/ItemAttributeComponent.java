package gtnhqol.chromatictooltips.core.component;

import gtnhqol.chromatictooltips.core.Env;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipFontContext;
import java.util.Objects;

public class ItemAttributeComponent implements ITooltipComponent {

    private final static int ICON_SIZE = 8;
    private final static int SPACE = 3;

    private final String resourceLocation;
    private final int marginLeft = ICON_SIZE + SPACE;
    private final String title;

    public ItemAttributeComponent(String path, String title) {
        this(path.contains(":") ? path : "chromatictooltips:" + path, title, true);
    }

    private ItemAttributeComponent(String resourceLocation, String title, boolean resolved) {
        this.resourceLocation = resourceLocation;
        this.title = title;
    }

    @Override
    public int getWidth() {
        return TooltipFontContext.getStringWidth(this.title) + this.marginLeft;
    }

    @Override
    public int getHeight() {
        return TooltipFontContext.getFontHeight() - getSpacing();
    }

    @Override
    public int getSpacing() {
        return TooltipFontContext.DEFAULT_SPACING;
    }

    @Override
    public void draw(int x, int y, int availableWidth, TooltipContext context) {
        drawIcon(x, y - 16f / 20f);
        TooltipFontContext.drawString(this.title, x + this.marginLeft, y);
    }

    private void drawIcon(double x, double y) {
        Env.canvas.texture(this.resourceLocation, x, y, ICON_SIZE, ICON_SIZE, 0, 0, 1, 1, 0xFFFFFFFF);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.title, this.resourceLocation);
    }

    @Override
    public boolean equals(Object obj) {

        if (obj instanceof ItemAttributeComponent other) {
            return this.title.equals(other.title) && this.resourceLocation
                .equals(other.resourceLocation);
        }

        return false;
    }

}
