package gtnhqol.chromatictooltips.fabric.mixin;

import java.util.List;

import gtnhqol.chromatictooltips.fabric.FabricTooltips;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every vanilla and mod tooltip ends in this method. */
//#if <=1.21.1
@Mixin(GuiGraphics.class)
//#else
@Mixin(GuiGraphicsExtractor.class)
//#endif
public class TooltipMixin {

    //#if <=1.21.1
    @Inject(method = "renderTooltipInternal", at = @At("HEAD"), cancellable = true)
    private void chromatictooltips$tooltip(Font font, List<ClientTooltipComponent> parts, int x, int y,
            ClientTooltipPositioner positioner, CallbackInfo ci) {
    //#elif <=26.2
    @Inject(method = "tooltip", at = @At("HEAD"), cancellable = true)
    private void chromatictooltips$tooltip(Font font, List<ClientTooltipComponent> parts, int x, int y,
            ClientTooltipPositioner positioner, Identifier style, CallbackInfo ci) {
    //#elif <=26.3
    @Inject(method = "tooltip", at = @At("HEAD"), cancellable = true)
    private void chromatictooltips$tooltip(Font font, List<ClientTooltipComponent> parts, int x, int y,
            ClientTooltipPositioner positioner, Identifier style, boolean extra, CallbackInfo ci) {
    //#else
    @Inject(method = "tooltip", at = @At("HEAD"), cancellable = true)
    private void chromatictooltips$tooltip(Font font, List<ClientTooltipComponent> parts, int x, int y,
            ClientTooltipPositioner positioner, Identifier style, int extra, CallbackInfo ci) {
    //#endif
        if (FabricTooltips.intercept(parts)) ci.cancel();
    }
}
