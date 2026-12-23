package gtnhqol.chromatictooltips.core;

import java.util.List;

/**
 * One enchantment of the hovered item.
 *
 * @param type what it goes on, by the names of 1.7.10's enchantment types
 * @param name the translated name with its level
 * @param hint explanation lines, empty when the language has none
 */
public record EnchantmentData(Type type, String name, List<String> hint) {

    /** In the order 1.7.10 lists them, with the color and icon each gets. */
    public enum Type {
        ALL("§e", "star"),
        ARMOR("§6", "chestplate"),
        ARMOR_FEET("§2", "boots"),
        ARMOR_LEGS("§5", "leggings"),
        ARMOR_TORSO("§d", "chestplate"),
        ARMOR_HEAD("§b", "helmet"),
        WEAPON("§4", "sword"),
        DIGGER("§a", "pickaxe"),
        FISHING_ROD("§3", "fishing"),
        BREAKABLE("§e", "star"),
        BOW("§9", "bow");

        public final String color;
        public final String icon;

        Type(String color, String icon) {
            this.color = color;
            this.icon = icon;
        }
    }
}
