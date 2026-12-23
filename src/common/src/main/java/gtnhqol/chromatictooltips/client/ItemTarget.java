package gtnhqol.chromatictooltips.client;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
//#if >=26.1.2
import java.util.Objects;
//#endif
import java.util.function.Supplier;

import gtnhqol.chromatictooltips.ChromaticTooltips;
import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.EnchantmentData;
import gtnhqol.chromatictooltips.core.ItemStats;
import gtnhqol.chromatictooltips.core.TooltipTarget;
import gtnhqol.chromatictooltips.core.color.TooltipPalette;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//#if >=1.21.1
import net.minecraft.core.component.DataComponents;
//#else
import net.minecraft.world.item.MapItem;
//#endif

/** The hovered item. */
public final class ItemTarget implements TooltipTarget {

    /** What the hook read out of the game's own lines; the lines themselves are not shown again. */
    record Parts(List<ItemStats.Modifier> modifiers, boolean unbreakable, List<EnchantmentData> enchantments) {

        static final Parts NONE = new Parts(List.of(), false, List.of());
    }

    private final ItemStack stack;
    private final String displayName;
    private final List<Object> information;
    private final Parts parts;
    private List<String> tags;

    ItemTarget(ItemStack stack, String displayName, List<Object> information, Parts parts) {
        this.stack = stack.copy();
        this.displayName = displayName;
        this.information = information;
        this.parts = parts;
    }

    public ItemStack stack() {
        return this.stack;
    }

    @Override
    public List<ItemStats.Modifier> modifiers() {
        return this.parts.modifiers();
    }

    @Override
    public boolean unbreakable() {
        return this.parts.unbreakable();
    }

    @Override
    public List<EnchantmentData> enchantments() {
        return this.parts.enchantments();
    }

    @Override
    public int[] durability() {
        return ItemData.durability(this.stack);
    }

    @Override
    public int burnTime() {
        //#if <=26.2
        return ChromaticTooltips.platform().burnTime(this.stack);
        //#else
        return ItemData.burnTime(this.stack);
        //#endif
    }

    @Override
    public ItemStats.Food food() {
        return ItemData.food(this.stack);
    }

    @Override
    public int maxStackSize() {
        return this.stack.getMaxStackSize();
    }

    @Override
    public long containerAmount() {
        final var screen = Tooltips.screen();

        if (!(screen instanceof AbstractContainerScreen<?> container)) return -1;

        final Slot hovered = ChromaticTooltips.platform().hoveredSlot(screen);
        if (hovered == null || !hovered.hasItem()) return -1;

        long amount = 0;
        for (Slot slot : container.getMenu().slots) {
            if (slot.container == hovered.container && slot.hasItem() && sameData(this.stack, slot.getItem())) {
                amount += slot.getItem().getCount();
            }
        }
        return amount == 0 ? -1 : amount;
    }

    private static boolean sameData(ItemStack a, ItemStack b) {
        //#if >=1.21.1
        return ItemStack.isSameItemSameComponents(a, b);
        //#else
        return ItemStack.isSameItemSameTags(a, b);
        //#endif
    }

    @Override
    public boolean isFluidContainer() {
        return ChromaticTooltips.platform().fluidIn(this.stack) != null;
    }

    @Override
    public long fluidAmount() {
        final var fluid = ChromaticTooltips.platform().fluidIn(this.stack);
        return fluid == null ? 0 : fluid.amount();
    }

    @Override
    public List<String> tagNames() {
        if (this.tags == null) this.tags = ItemData.tagNames(this.stack);
        return this.tags;
    }

    @Override
    public List<String> oreNames() {
        return ItemData.oreNames(tagNames());
    }

    @Override
    public String tagValue(String[] path) {
        return ItemData.tagValue(this.stack, path);
    }

    @Override
    public String modName() {
        return ChromaticTooltips.platform()
            .modName(BuiltInRegistries.ITEM.getKey(this.stack.getItem()).getNamespace());
    }

    /** A container takes the colors of the fluid in it. */
    @Override
    public Supplier<TooltipPalette> paletteSource() {
        final var fluid = ChromaticTooltips.platform().fluidIn(this.stack);

        if (fluid != null) {
            return ItemPalette.fluid(fluid.fluid());
        }

        //#if <=1.21.1
        return ItemPalette.item(this.stack, index -> ChromaticTooltips.platform().itemTint(this.stack, index));
        //#else
        return ItemPalette.item(this.stack, index -> 0xFFFFFF);
        //#endif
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
        final Integer map = mapNumber();

        if (Config.itemId.isEnabled()) {
            final String id = String.format(" #%04d", BuiltInRegistries.ITEM.getId(this.stack.getItem()));
            // In 1.7.10 the map number is the item's damage, shown after the id.
            return map == null ? id : id + "/" + map;
        }

        return map != null && !hasCustomName() ? " #" + map : "";
    }

    private Integer mapNumber() {
        if (!this.stack.is(Items.FILLED_MAP)) return null;

        //#if >=1.21.1
        final var map = this.stack.get(DataComponents.MAP_ID);
        return map == null ? null : map.id();
        //#else
        return MapItem.getMapId(this.stack);
        //#endif
    }

    private boolean hasCustomName() {
        //#if >=1.21.1
        return this.stack.get(DataComponents.CUSTOM_NAME) != null;
        //#else
        return this.stack.hasCustomHoverName();
        //#endif
    }

    @Override
    public boolean sameSubject(TooltipTarget other) {
        if (!(other instanceof ItemTarget item) || !ItemStack.isSameItem(this.stack, item.stack)) return false;

        //#if >=26.1.2
        // A data pack can give one item several looks, as separate items or damage values did in 1.7.10.
        if (!Objects.equals(this.stack.get(DataComponents.ITEM_MODEL), item.stack.get(DataComponents.ITEM_MODEL))) {
            return false;
        }
        //#endif

        return variant().equals(item.variant());
    }

    /** What 1.7.10 kept in the damage value, which tells two stacks of one item apart. As there, wear does not. */

    private List<Object> variant() {
        //#if >=1.21.1
        return Arrays.asList(
            this.stack.get(DataComponents.POTION_CONTENTS),
            this.stack.get(DataComponents.CUSTOM_MODEL_DATA),
            mapNumber(),
            this.stack.isDamageableItem() ? 0 : this.stack.getDamageValue());
        //#else
        final var tag = this.stack.getTag();
        return Arrays.asList(
            tag == null ? null : tag.get("Potion"),
            tag == null ? null : tag.get("CustomModelData"),
            mapNumber(),
            this.stack.isDamageableItem() ? 0 : this.stack.getDamageValue());
        //#endif
    }

    @Override
    public boolean equivalentTo(TooltipTarget other) {
        //#if >=1.21.1
        return other instanceof ItemTarget item && ItemStack.isSameItemSameComponents(this.stack, item.stack)
        //#else
        return other instanceof ItemTarget item && ItemStack.isSameItemSameTags(this.stack, item.stack)
        //#endif
            && this.information.equals(item.information) && this.displayName.equals(item.displayName)
            && this.parts.equals(item.parts);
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
        // Another variant switches colors at once, as another damage value did.
        return (long) variant().hashCode() << 32 | BuiltInRegistries.ITEM.getId(this.stack.getItem());
    }
}
