package gtnhqol.chromatictooltips.fabric.mixin;

import java.util.List;

import gtnhqol.chromatictooltips.client.Tooltips;
import gtnhqol.chromatictooltips.fabric.FabricTooltips;
import net.minecraft.client.gui.Font;
import net.minecraft.world.item.ItemStack;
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

/**
 * Every vanilla and mod tooltip ends in this method. The priority puts this after mods that draw the tooltip themselves
 * from its start, such as Equipment Compare (1002).
 */
//#if <=1.21.1
@Mixin(value = GuiGraphics.class, priority = 1100)
//#else
@Mixin(value = GuiGraphicsExtractor.class, priority = 1100)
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
        if (!Tooltips.laidOutElsewhere() && FabricTooltips.intercept(parts)) ci.cancel();
    }

    //#if <=1.21.1
    @Inject(method = "renderTooltip(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V",
            at = @At("HEAD"))
    //#else
    @Inject(method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V",
            at = @At("HEAD"))
    //#endif
    private void chromatictooltips$stack(Font font, ItemStack stack, int x, int y, CallbackInfo ci) {
        FabricTooltips.given(stack);
    }
    //#if >=26.4

    @Inject(method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;"
            + "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;II)V", at = @At("HEAD"))
    private void chromatictooltips$placedStack(Font font, ItemStack stack, ClientTooltipPositioner positioner, int x,
            int y, CallbackInfo ci) {
        FabricTooltips.given(stack);
    }
    //#endif
}
