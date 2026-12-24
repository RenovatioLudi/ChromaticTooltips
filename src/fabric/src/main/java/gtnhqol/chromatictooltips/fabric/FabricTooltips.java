package gtnhqol.chromatictooltips.fabric;

import java.util.List;

import gtnhqol.chromatictooltips.client.Tooltips;
import gtnhqol.chromatictooltips.fabric.mixin.AbstractContainerScreenAccessor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;

/**
 * Fabric has no tooltip event that names the item, so the stack asked for, or else the hovered slot, is checked
 * against the first line.
 */
public final class FabricTooltips {

    /** The stack the game was last asked to show a tooltip for: a chat link, a trade offer. */
    private static ItemStack given;

    private FabricTooltips() {
    }

    public static void given(ItemStack stack) {
        given = stack;
    }

    public static boolean intercept(List<ClientTooltipComponent> parts) {
        final ItemStack asked = given;
        given = null;
        // A request that another tooltip replaced before it was drawn must not stand in for the hovered slot.
        final ItemStack stack = asked != null && Tooltips.names(parts, asked) ? asked : hoveredStack();
        return Tooltips.intercept(parts, stack, true);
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
