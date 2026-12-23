package gtnhqol.chromatictooltips.fabric;

import java.util.List;

import gtnhqol.chromatictooltips.client.Tooltips;
import gtnhqol.chromatictooltips.fabric.mixin.AbstractContainerScreenAccessor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;

/** Fabric has no tooltip event that names the item, so the hovered slot is checked against the first line. */
public final class FabricTooltips {

    private FabricTooltips() {
    }

    public static boolean intercept(List<ClientTooltipComponent> parts) {
        return Tooltips.intercept(parts, hoveredStack(), true);
    }

    private static ItemStack hoveredStack() {
        if (!(Tooltips.screen() instanceof AbstractContainerScreen<?> screen)) return null;

        var slot = ((AbstractContainerScreenAccessor) screen).chromatictooltips$hoveredSlot();
        if (slot == null) return null;

        //#if >=26.4
        return slot.slot().getItem();
        //#else
        return slot.getItem();
        //#endif
    }
}
