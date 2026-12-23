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

    /** "modid:path" of the item or fluid. */
    default String registryName() {
        return "";
    }

    /** Names that "$..." filters look through. */
    default List<String> oreNames() {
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
