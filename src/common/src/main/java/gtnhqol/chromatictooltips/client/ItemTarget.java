package gtnhqol.chromatictooltips.client;

import java.util.List;
import java.util.Locale;

import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.TooltipTarget;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//#if >=1.21.1
import net.minecraft.core.component.DataComponents;
//#else
import net.minecraft.world.item.MapItem;
//#endif

/** The hovered item. */
public final class ItemTarget implements TooltipTarget {

    private final ItemStack stack;
    private final String displayName;
    private final List<Object> information;

    public ItemTarget(ItemStack stack, String displayName, List<Object> information) {
        this.stack = stack.copy();
        this.displayName = displayName;
        this.information = information;
    }

    public ItemStack stack() {
        return this.stack;
    }

    @Override
    public boolean isItem() {
        return true;
    }

    @Override
    public String displayName() {
        return this.displayName;
    }

    @Override
    public List<?> informationLines() {
        return this.information;
    }

    @Override
    public String idSuffix() {
        if (Config.itemId.isEnabled()) {
            return String.format(" #%04d", BuiltInRegistries.ITEM.getId(this.stack.getItem()));
        }

        if (this.stack.is(Items.FILLED_MAP)) {
            //#if >=1.21.1
            final var map = this.stack.get(DataComponents.MAP_ID);
            if (map != null && this.stack.get(DataComponents.CUSTOM_NAME) == null) return " #" + map.id();
            //#else
            final Integer map = MapItem.getMapId(this.stack);
            if (map != null && !this.stack.hasCustomHoverName()) return " #" + map;
            //#endif
        }

        return "";
    }

    @Override
    public boolean sameSubject(TooltipTarget other) {
        return other instanceof ItemTarget item && ItemStack.isSameItem(this.stack, item.stack);
    }

    @Override
    public boolean equivalentTo(TooltipTarget other) {
        //#if >=1.21.1
        return other instanceof ItemTarget item && ItemStack.isSameItemSameComponents(this.stack, item.stack)
        //#else
        return other instanceof ItemTarget item && ItemStack.isSameItemSameTags(this.stack, item.stack)
        //#endif
            && this.information.equals(item.information) && this.displayName.equals(item.displayName);
    }

    @Override
    public long stackAmount() {
        return this.stack.getCount();
    }

    @Override
    public String registryName() {
        return BuiltInRegistries.ITEM.getKey(this.stack.getItem()).toString();
    }

    @Override
    public String rarityName() {
        return this.stack.getRarity().name().toLowerCase(Locale.ROOT);
    }

    @Override
    public int damage() {
        return this.stack.getDamageValue();
    }

    @Override
    public long smoothKey() {
        return BuiltInRegistries.ITEM.getId(this.stack.getItem());
    }
}
