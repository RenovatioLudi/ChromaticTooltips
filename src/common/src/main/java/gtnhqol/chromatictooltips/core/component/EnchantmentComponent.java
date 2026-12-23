package gtnhqol.chromatictooltips.core.component;

import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.Env;
import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipFontContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class EnchantmentComponent implements ITooltipComponent {

    private final static int ICON_SIZE = 8;
    private final static int SPACE = 3;

    private final String resourceLocation;
    private final int marginLeft;
    private final String title;
    private final List<String> hint;
    private int colorCodeIndex = 15;

    public EnchantmentComponent(String path, String title, List<String> hint) {
        this(path.contains(":") ? path : "chromatictooltips:" + path, title, hint, true);
    }

    private EnchantmentComponent(String resourceLocation, String title, List<String> hint, boolean resolved) {
        this.hint = Config.enchantmentHint.isEnabled() ? hint : Collections.emptyList();
        this.colorCodeIndex = TextUtil.getColorCodeIndex(title);
        this.resourceLocation = resourceLocation;
        this.title = title;

        this.marginLeft = Config.enchantmentIcons.isEnabled() ? ICON_SIZE + SPACE : 0;
    }

    @Override
    public int getWidth() {
        int width = TooltipFontContext.getStringWidth(this.title);

        for (String line : this.hint) {
            width = Math.max(width, TooltipFontContext.getStringWidth(line));
        }

        return width + this.marginLeft;
    }

    @Override
    public int getHeight() {
        return (this.hint.size() + 1) * TooltipFontContext.getFontHeight() - getSpacing();
    }

    @Override
    public int getSpacing() {
        return TooltipFontContext.DEFAULT_SPACING;
    }

    @Override
    public ITooltipComponent[] paginate(TooltipContext context, int maxWidth, int maxHeight) {

        if (this.hint.isEmpty()) {
            return new ITooltipComponent[] { this };
        }

        final List<String> lines = new ArrayList<>();

        maxWidth -= this.marginLeft + TooltipFontContext.getStringWidth("  ");

        for (String line : this.hint) {
            boolean firstLine = true;
            for (String wrappedLine : TooltipFontContext.listFormattedStringToWidth(line, maxWidth)) {
                lines.add(
                    "§8§o"
                        + (firstLine ? "- " : "  ")
                        + wrappedLine);
                firstLine = false;
            }
        }

        return new ITooltipComponent[] { new EnchantmentComponent(resourceLocation, this.title, lines, true) };
    }

    public String getTitle() {
        return this.title;
    }

    public List<String> getHint() {
        return this.hint;
    }

    @Override
    public void draw(int x, int y, int availableWidth, TooltipContext context) {
        final int lineHeight = TooltipFontContext.getFontHeight();

        if (Config.enchantmentIcons.isEnabled()) {
            drawIcon(x, y - 16f / 20f);
            x += this.marginLeft;
        }

        TooltipFontContext.drawString(this.title, x, y);
        y += lineHeight;

        for (String line : this.hint) {
            TooltipFontContext.drawString(line, x, y);
            y += lineHeight;
        }
    }

    private void drawIcon(double x, double y) {
        final int color = TooltipFontContext.getColor(this.colorCodeIndex);
        final int shadow = TooltipFontContext.getColorShadow(this.colorCodeIndex);

        Env.canvas.texture(this.resourceLocation, x + 1, y + 1, ICON_SIZE, ICON_SIZE, 0, 0, 1, 1, 0xFF000000 | shadow);
        Env.canvas.texture(this.resourceLocation, x, y, ICON_SIZE, ICON_SIZE, 0, 0, 1, 1, 0xFF000000 | color);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.title, this.hint, this.resourceLocation);
    }

    @Override
    public boolean equals(Object obj) {

        if (obj instanceof EnchantmentComponent other) {
            return this.title.equals(other.title) && this.hint.equals(other.hint)
                && this.resourceLocation
                    .equals(other.resourceLocation);
        }

        return false;
    }

}
