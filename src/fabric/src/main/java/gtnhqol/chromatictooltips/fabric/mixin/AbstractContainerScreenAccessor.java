package gtnhqol.chromatictooltips.fabric.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
//#if >=26.4
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.spongepowered.asm.mixin.gen.Invoker;
//#else
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.gen.Accessor;
//#endif

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {

    //#if >=26.4
    @Invoker("getHoveredSlot")
    SlotWidget chromatictooltips$hoveredSlot();
    //#else
    @Accessor("hoveredSlot")
    Slot chromatictooltips$hoveredSlot();
    //#endif
}
