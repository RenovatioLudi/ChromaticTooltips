package gtnhqol.chromatictooltips.core;

import java.util.ArrayList;
import java.util.List;

import gtnhqol.chromatictooltips.core.component.ITooltipComponent;
import gtnhqol.chromatictooltips.core.component.ItemAttributeComponent;
import gtnhqol.chromatictooltips.core.component.TextComponent;

/** One row of the stats section: a text line, and for some a small icon with a number (api/ItemStats). */
public class ItemStats {

    /** An attribute modifier of the item. The operation is 0 to add, 1 or 2 to multiply. */
    public record Modifier(String id, String name, double amount, int operation) {}

    /** A potion effect the item gives when eaten; the duration is in ticks, negative for endless. */
    public record Effect(String name, boolean bad, int amplifier, int duration, float probability) {}

    /** What eating the item restores, in half points. */
    public record Food(int hunger, float saturation, List<Effect> effects) {}

    private final String textLine;
    private final String iconLine;
    private final String icon;
    private final int order;

    private ItemStats(String textLine, String iconLine, String icon, int order) {
        this.textLine = textLine;
        this.iconLine = iconLine;
        this.icon = icon;
        this.order = order;
    }

    private static int order(double value) {
        return (int) (100 * value);
    }

    public boolean hasIcon() {
        return this.icon != null;
    }

    public int getOrder() {
        return this.order;
    }

    public ITooltipComponent getIconComponent() {
        return new ItemAttributeComponent(this.icon, this.iconLine);
    }

    public ITooltipComponent getTextComponent() {
        return new TextComponent(TextUtil.applyBaseColorIfAbsent(this.textLine, TextUtil.BASE_COLOR));
    }

    /** The stats of the target in the order the original lists them, highest first. */
    public static List<ItemStats> of(TooltipTarget target) {
        final List<ItemStats> stats = new ArrayList<>();

        for (Modifier modifier : target.modifiers()) {
            stats.add(modifier(modifier));
        }

        if (target.unbreakable()) {
            stats.add(new ItemStats(Env.lang.apply("item.unbreakable", new Object[0]), null, null, -10_000));
        }

        final int[] durability = target.durability();
        if (Config.durability.isEnabled() && durability != null) {
            final String left = NumberFormat.formatNumber(durability[0]);
            final String max = NumberFormat.formatNumber(durability[1]);
            stats.add(
                new ItemStats(
                    TextUtil.translate("enricher.attributes.durability.text", left, max),
                    TextUtil.translate("enricher.attributes.durability.icon", left, max),
                    "attributes/durability.png",
                    -10_010));
        }

        if (Config.burnTime.isEnabled() && target.burnTime() > 0) {
            stats.add(valued("fuel", target.burnTime(), target.burnTime(), order(target.burnTime())));
        }

        final Food food = target.food();
        if (food != null) {
            if (Config.foodStats.isEnabled() && food.hunger() > 0) {
                stats.add(valued("hunger", food.hunger() / 2f, food.hunger(), 10_001));

                if (food.saturation() > 0) {
                    final double saturation = Math.min(20, food.saturation());
                    stats.add(valued("saturation", saturation / 2f, saturation, 10_000));
                }
            }

            if (Config.foodEffects.isEnabled()) {
                for (Effect effect : food.effects()) {
                    stats.add(effect(effect));
                }
            }
        }

        stats.sort((a, b) -> Double.compare(b.order, a.order));
        return stats;
    }

    /** armor, fuel, hunger or saturation: a language line and an icon of the same name. */
    private static ItemStats valued(String kind, double shown, double value, int order) {
        final String number = NumberFormat.formatNumber(shown);
        return new ItemStats(
            TextUtil.translate("enricher.attributes." + kind + ".text", number),
            TextUtil.translate("enricher.attributes." + kind + ".icon", number),
            "attributes/" + kind + ".png",
            order);
    }

    private static ItemStats modifier(Modifier modifier) {
        final double amount = modifier.operation() != 0 ? modifier.amount() * 100 : modifier.amount();

        if ("armor".equals(modifier.id()) && modifier.operation() == 0) {
            return valued("armor", amount, amount, order(amount));
        }

        final String icon = switch (modifier.id()) {
            case "attack_damage" -> "attributes/attack_damage.png";
            case "max_health" -> "attributes/max_health.png";
            case "knockback_resistance" -> "attributes/knockback_resistance.png";
            case "movement_speed" -> "attributes/movement_speed.png";
            default -> null;
        };
        final String kind = modifier.operation() == 0 ? "addition" : "percent";
        final String direction = amount >= 0 ? "plus" : "minus";
        final String number = NumberFormat.formatNumber(Math.abs(amount));

        return new ItemStats(
            TextUtil.translate("enricher.attributes." + kind + ".text." + direction, number, modifier.name()),
            TextUtil.translate("enricher.attributes." + kind + ".icon." + direction, number),
            icon,
            order(amount));
    }

    private static ItemStats effect(Effect effect) {
        String line = effect.name().trim();

        if (effect.amplifier() > 0) {
            final String key = "enchantment.level." + (effect.amplifier() + 1);
            line += " " + (Env.hasLang.test(key) ? Env.lang.apply(key, new Object[0]).trim()
                : NumberFormat.formatNumber(effect.amplifier() + 1));
        }

        final String key = "enricher.attributes.food.potion.text." + (effect.bad() ? "minus" : "plus");
        final String text = effect.probability() < 1.0F
            ? TextUtil.translate(
                key + ".probability",
                line,
                duration(effect.duration()),
                Math.round(effect.probability() * 100.0F))
            : TextUtil.translate(key, line, duration(effect.duration()));

        return new ItemStats(text, null, null, order(effect.duration() / 1200));
    }

    private static String duration(int ticks) {
        if (ticks < 0 || ticks >= 32767) return "**:**";

        final int seconds = ticks / 20;
        return seconds / 60 + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60;
    }
}
