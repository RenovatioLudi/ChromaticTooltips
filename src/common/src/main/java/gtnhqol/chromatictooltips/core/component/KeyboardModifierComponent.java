package gtnhqol.chromatictooltips.core.component;

import java.util.Locale;
import java.util.Arrays;
import java.util.EnumSet;

import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipFontContext;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.Env;

public class KeyboardModifierComponent implements ITooltipComponent {

    protected EnumSet<TooltipModifier> supportedModifiers;
    protected TooltipModifier activeModifier;
    protected String text = "";

    public KeyboardModifierComponent(EnumSet<TooltipModifier> supportedModifiers, TooltipModifier activeModifier) {
        this.supportedModifiers = supportedModifiers;
        this.activeModifier = activeModifier;
        refreshText();
    }

    protected void refreshText() {
        this.text = "";

        for (TooltipModifier modifier : Arrays
            .asList(TooltipModifier.SHIFT, TooltipModifier.CTRL, TooltipModifier.ALT)) {
            if (this.supportedModifiers.contains(modifier)) {
                final String state = this.activeModifier == modifier ? "active" : "inactive";
                this.text += TextUtil.translate(
                    "enricher.keyboard-modifier." + modifier.name().toLowerCase(Locale.ROOT) + "." + state) + " ";
            }
        }

        this.text = this.text.trim();
    }

    @Override
    public int getWidth() {
        return TooltipFontContext.getStringWidth(this.text);
    }

    @Override
    public int getHeight() {
        return this.supportedModifiers.isEmpty() ? 0 : Env.FONT_HEIGHT;
    }

    @Override
    public int getSpacing() {
        return 0;
    }

    @Override
    public ITooltipComponent[] paginate(TooltipContext context, int maxWidth, int maxHeight) {
        refreshText();
        return new ITooltipComponent[] { this };
    }

    @Override
    public void draw(int x, int y, int availableWidth, TooltipContext context) {
        TooltipFontContext.drawString(this.text, x, y);
    }

    @Override
    public int hashCode() {
        return this.text.hashCode();
    }

    @Override
    public boolean equals(Object obj) {
        if (obj instanceof KeyboardModifierComponent other) {
            return this.text.equals(other.text);
        }
        return false;
    }
}
