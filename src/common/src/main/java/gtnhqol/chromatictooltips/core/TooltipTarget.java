package gtnhqol.chromatictooltips.core;

import java.util.List;
import java.util.function.Supplier;

import gtnhqol.chromatictooltips.core.color.TooltipPalette;

/** What a tooltip is about: an item, a fluid or nothing (api/TooltipTarget). The game side supplies the data. */
public interface TooltipTarget {

    TooltipTarget EMPTY = new TooltipTarget() {};

    default boolean isItem() {
        return false;
    }

    default boolean isFluid() {
        return false;
    }

    /** The same item (any size; damage ignored for damageable items) or the same fluid. */
    default boolean sameSubject(TooltipTarget other) {
        return true;
    }

    /** Same item and data, or same fluid. */
    default boolean equivalentTo(TooltipTarget other) {
        return true;
    }

    /** The name shown in the title, with its color codes. */
    default String displayName() {
        return "§cUnnamed";
    }

    /** What follows the title at the right edge (" #0001"), or empty. */
    default String idSuffix() {
        return "";
    }

    /** The item's own tooltip lines, without the name: legacy strings and components. */
    default List<?> informationLines() {
        return List.of();
    }

    default long stackAmount() {
        return 0;
    }

    default int maxStackSize() {
        return 64;
    }

    /** All items like this one in the inventory of the hovered slot, or -1 when no slot is hovered. */
    default long containerAmount() {
        return -1;
    }

    default boolean isFluidContainer() {
        return false;
    }

    /** Fluid in one container, in millibuckets. */
    default long fluidAmount() {
        return 0;
    }

    /** The attribute modifiers the item shows. */
    default List<ItemStats.Modifier> modifiers() {
        return List.of();
    }

    default boolean unbreakable() {
        return false;
    }

    /** {uses left, uses in all}, or null when the item does not wear out the usual way. */
    default int[] durability() {
        return null;
    }

    /** Ticks the item burns in a furnace. */
    default int burnTime() {
        return 0;
    }

    default ItemStats.Food food() {
        return null;
    }

    default List<EnchantmentData> enchantments() {
        return List.of();
    }

    /** The name of the mod that adds the item or fluid. */
    default String modName() {
        return "Minecraft";
    }

    /** "modid:path" of the item or fluid. */
    default String registryName() {
        return "";
    }

    /** Names that "$..." filters look through. */
    default List<String> oreNames() {
        return List.of();
    }

    /** The tags as the Ctrl list shows them. */
    default List<String> tagNames() {
        return List.of();
    }

    default String rarityName() {
        return "";
    }

    default int damage() {
        return 0;
    }

    /** The data value at the path as a string, or null. */
    default String tagValue(String[] path) {
        return null;
    }

    /** Stays the same while the target's own colors animate. */
    default long smoothKey() {
        return 0L;
    }

    /** The live palette of the target, or null. */
    default Supplier<TooltipPalette> paletteSource() {
        return null;
    }
}
