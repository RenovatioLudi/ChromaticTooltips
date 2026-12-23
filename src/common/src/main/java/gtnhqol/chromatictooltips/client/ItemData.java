package gtnhqol.chromatictooltips.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import gtnhqol.chromatictooltips.core.EnchantmentData;
import gtnhqol.chromatictooltips.core.Env;
import gtnhqol.chromatictooltips.core.ItemStats;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
//#if >=1.21.1
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.component.CustomData;
//#endif
//#if >=26.3
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
//#endif
//#if >=26.1.2
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif

/** What the sections need to know about a stack. */
final class ItemData {

    private static final Pattern NUMBER = Pattern.compile("[0-9]+(?:\\.[0-9]+)?");

    private ItemData() {}

    /** The translation key of the line itself or of a part appended to it, starting with the prefix. */
    static TranslatableContents translated(Component line, String prefix) {
        if (line.getContents() instanceof TranslatableContents contents && contents.getKey().startsWith(prefix)) {
            return contents;
        }

        for (Component part : line.getSiblings()) {
            final TranslatableContents found = translated(part, prefix);
            if (found != null) return found;
        }
        return null;
    }

    /** The part of the line that makes it an attribute line, or null. */
    static TranslatableContents attributeLine(Component line) {
        final TranslatableContents found = translated(line, "attribute.modifier.");
        return found != null ? found : translated(line, "neoforge.modifier.");
    }

    /**
     * An attribute line such as "+3 Armor" as data, or null when it has no number. Reading the line keeps the number
     * and the hiding rules of the version that is running; percentages are already times 100.
     */
    static ItemStats.Modifier modifier(TranslatableContents contents, ItemStack stack, boolean mainHand) {
        // attribute.modifier.<plus|take|equals>.<operation>(number, name), or NeoForge's
        // neoforge.modifier.<plus|take>(neoforge.value.<flat|percent>(number), name)
        final String[] key = contents.getKey().split("\\.");
        final Object[] args = contents.getArgs();

        if (key.length < 3 || args.length < 2 || !(args[1] instanceof Component name)) return null;

        Object value = args[0];
        final int operation;

        if ("neoforge".equals(key[0])) {
            if (!(value instanceof Component component
                && component.getContents() instanceof TranslatableContents inner
                && inner.getArgs().length == 1)) return null;

            if ("neoforge.value.flat".equals(inner.getKey())) {
                operation = 0;
            } else if ("neoforge.value.percent".equals(inner.getKey())) {
                operation = 1;
            } else {
                return null;
            }
            value = inner.getArgs()[0];
        } else {
            if (key.length != 4) return null;
            operation = key[3].charAt(0) - '0';
        }

        final Matcher number = NUMBER
            .matcher(value instanceof Component component ? component.getString() : String.valueOf(value));
        if (!number.find()) return null;

        double amount = Double.parseDouble(number.group());
        if ("take".equals(key[2])) amount = -amount;

        final String attribute = name.getContents() instanceof TranslatableContents translation
            ? translation.getKey().substring(translation.getKey().lastIndexOf('.') + 1) : name.getString();

        //#if >=1.21.1
        // 1.20.1 counts Sharpness into the line itself, as 1.7.10 did; later versions leave it out. Only the item's
        // own damage, the line written with "equals", gets it.
        if (mainHand && "equals".equals(key[2]) && operation == 0 && "attack_damage".equals(attribute)) {
            final int sharpness = enchantmentLevel(stack, "sharpness");
            if (sharpness > 0) amount += 0.5 * sharpness + 0.5;
        }
        //#endif

        return new ItemStats.Modifier(attribute, name.getString(), amount, operation);
    }

    static List<ItemStats.Effect> effects(List<MobEffectInstance> instances, float probability,
        List<ItemStats.Effect> into) {
        for (MobEffectInstance instance : instances) {
            //#if 1.20.1
            final MobEffect effect = instance.getEffect();
            //#else
            final MobEffect effect = instance.getEffect().value();
            //#endif
            into.add(
                new ItemStats.Effect(
                    effect.getDisplayName().getString(),
                    effect.getCategory() == MobEffectCategory.HARMFUL,
                    instance.getAmplifier(),
                    instance.getDuration(),
                    probability));
        }
        return into;
    }

    static ItemStats.Food food(ItemStack stack) {
        final List<ItemStats.Effect> effects = new ArrayList<>();
        //#if 1.20.1
        final var food = stack.getItem().getFoodProperties();
        if (food == null) return null;

        for (var pair : food.getEffects()) {
            effects(List.of(pair.getFirst()), pair.getSecond(), effects);
        }
        return new ItemStats.Food(
            food.getNutrition(),
            food.getNutrition() * food.getSaturationModifier() * 2.0F,
            effects);
        //#elif 1.21.1
        final var food = stack.get(DataComponents.FOOD);
        if (food == null) return null;

        for (var possible : food.effects()) {
            effects(List.of(possible.effect()), possible.probability(), effects);
        }
        return new ItemStats.Food(food.nutrition(), food.saturation(), effects);
        //#else
        final var food = stack.get(DataComponents.FOOD);
        if (food == null) return null;

        final Consumable consumable = stack.get(DataComponents.CONSUMABLE);
        if (consumable != null) {
            for (ConsumeEffect effect : consumable.onConsumeEffects()) {
                if (effect instanceof ApplyStatusEffectsConsumeEffect apply) {
                    effects(apply.effects(), apply.probability(), effects);
                }
            }
        }
        return new ItemStats.Food(food.nutrition(), food.saturation(), effects);
        //#endif
    }

    /** {left, all} for things with the plain durability bar, else null. */
    static int[] durability(ItemStack stack) {
        if (!stack.isDamageableItem() || stack.getMaxStackSize() > 1) return null;

        final int max = stack.getMaxDamage();
        if (max <= 0) return null;

        // Items that draw something else in the bar (charge, fuel) keep their own lines.
        final ItemStack probe = stack.copy();
        probe.setDamageValue(Math.max(1, max / 2));
        if (Math.abs(probe.getBarWidth() - Math.round(13.0F - probe.getDamageValue() * 13.0F / max)) > 0) {
            return null;
        }

        return new int[] { max - stack.getDamageValue(), max };
    }

    static List<String> tagNames(ItemStack stack) {
        //#if <=1.21.1
        return stack.getTags().map(tag -> tag.location().toString()).sorted().toList();
        //#else
        return stack.typeHolder().tags().map(tag -> tag.location().toString()).sorted().toList();
        //#endif
    }

    /** The tags, and the ore dictionary name each stands for, so old "$ingot..." filters still match. */
    static List<String> oreNames(List<String> tags) {
        final List<String> names = new ArrayList<>(tags);

        for (String tag : tags) {
            final String old = oreName(tag.substring(tag.indexOf(':') + 1));
            if (old != null) names.add(old);
        }
        return names;
    }

    private static String oreName(String path) {
        switch (path) {
            case "logs": return "logWood";
            case "planks": return "plankWood";
            case "saplings": return "treeSapling";
            case "leaves": return "treeLeaves";
            default:
        }

        final int slash = path.indexOf('/');
        if (slash < 0) return null;

        final String kind = path.substring(0, slash);
        final String prefix = switch (kind) {
            case "ingots" -> "ingot";
            case "gems" -> "gem";
            case "dusts" -> "dust";
            case "nuggets" -> "nugget";
            case "ores" -> "ore";
            case "storage_blocks" -> "block";
            case "rods" -> "stick";
            case "plates" -> "plate";
            case "gears" -> "gear";
            case "dyes" -> "dye";
            default -> null;
        };
        if (prefix == null) return null;

        final StringBuilder name = new StringBuilder(prefix);
        for (String word : path.substring(slash + 1).split("[_/]")) {
            if (!word.isEmpty()) {
                name.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
            }
        }
        return name.toString();
    }

    /**
     * The data at a "tag.a.b" filter path as text: the item's own data first, then its components. Null when there
     * is none.
     */
    static String tagValue(ItemStack stack, String[] path) {
        //#if 1.20.1
        return text(walk(stack.getTag(), path, 0));
        //#else
        final CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        final Tag found = custom == null ? null : walk(custom.copyTag(), path, 0);
        if (found != null || path.length == 0) return text(found);

        if (Minecraft.getInstance().level == null) return null;

        final DataComponentType<?> type = componentType(path[0]);
        return type == null ? null : text(walk(encode(stack, type), path, 1));
        //#endif
    }

    //#if 1.21.1
    private static DataComponentType<?> componentType(String name) {
        final ResourceLocation id = ResourceLocation.tryParse(name);
        return id == null ? null : BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
    }

    //#elif >=26.1.2
    private static DataComponentType<?> componentType(String name) {
        final Identifier id = Identifier.tryParse(name);
        return id == null ? null : BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(id);
    }

    //#endif
    //#if >=1.21.1
    private static <T> Tag encode(ItemStack stack, DataComponentType<T> type) {
        final T value = stack.get(type);
        if (value == null || type.codec() == null) return null;

        return type.codec()
            .encodeStart(Minecraft.getInstance().level.registryAccess().createSerializationContext(NbtOps.INSTANCE), value)
            .result()
            .orElse(null);
    }

    //#endif
    private static Tag walk(Tag tag, String[] path, int from) {
        for (int i = from; i < path.length && tag != null; i++) {
            if (tag instanceof CompoundTag compound) {
                tag = compound.get(path[i]);
            } else if (tag instanceof ListTag list) {
                tag = list.get(Integer.parseInt(path[i]));
            } else {
                tag = null;
            }
        }
        return tag;
    }

    private static String text(Tag tag) {
        return tag == null ? null : tag.toString();
    }

    //#if >=1.21.1
    private static int enchantmentLevel(ItemStack stack, String name) {
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            final String id = entry.getKey().unwrapKey().map(key -> key.toString()).orElse("");
            if (id.contains("minecraft:" + name + "]")) return entry.getIntValue();
        }
        return 0;
    }

    //#endif
    /** Each enchantment of the stack with the line the game shows for it. */
    static List<Enchanted> enchantments(ItemStack stack) {
        final List<Enchanted> found = new ArrayList<>();
        //#if 1.20.1
        for (var entry : EnchantmentHelper.getEnchantments(stack).entrySet()) {
            final Enchantment enchantment = entry.getKey();
            final int level = entry.getValue();
            found.add(
                enchanted(
                    enchantment.getFullname(level),
                    type(enchantment),
                    enchantment.getDescriptionId(),
                    level == 1 && enchantment.getMaxLevel() == 1));
        }
        //#else
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            final Holder<Enchantment> holder = entry.getKey();
            final int level = entry.getIntValue();
            final Component description = holder.value().description();
            found.add(
                enchanted(
                    Enchantment.getFullname(holder, level),
                    type(holder),
                    description.getContents() instanceof TranslatableContents translation ? translation.getKey() : "",
                    level == 1 && holder.value().getMaxLevel() == 1));
        }
        //#endif
        return found;
    }

    /** An enchantment and the line that announces it, which the sections replace. */
    record Enchanted(String line, EnchantmentData data) {}

    private static Enchanted enchanted(Component line, EnchantmentData.Type type, String key, boolean oneLevel) {
        final String shown = line.getString();
        // 1.7.10 writes the numeral even for enchantments with a single level; modern names leave it out.
        String name = oneLevel ? shown + " " + Env.lang.apply("enchantment.level.1", new Object[0]) : shown;

        final var color = line.getStyle().getColor();
        if (color != null && color.getValue() == 0xFF5555) {
            name = "§c" + name;
        }

        final String hintKey = key + ".hint";
        final List<String> hint = !key.isEmpty() && Env.hasLang.test(hintKey)
            ? List.of(Env.lang.apply(hintKey, new Object[0]))
            : List.of();

        return new Enchanted(shown, new EnchantmentData(type, name, new ArrayList<>(hint)));
    }

    //#if 1.20.1
    private static EnchantmentData.Type type(Enchantment enchantment) {
        return switch (String.valueOf(enchantment.category)) {
            case "ARMOR", "WEARABLE" -> EnchantmentData.Type.ARMOR;
            case "ARMOR_FEET" -> EnchantmentData.Type.ARMOR_FEET;
            case "ARMOR_LEGS" -> EnchantmentData.Type.ARMOR_LEGS;
            case "ARMOR_CHEST" -> EnchantmentData.Type.ARMOR_TORSO;
            case "ARMOR_HEAD" -> EnchantmentData.Type.ARMOR_HEAD;
            case "WEAPON", "TRIDENT" -> EnchantmentData.Type.WEAPON;
            case "DIGGER" -> EnchantmentData.Type.DIGGER;
            case "FISHING_ROD" -> EnchantmentData.Type.FISHING_ROD;
            case "BREAKABLE" -> EnchantmentData.Type.BREAKABLE;
            case "BOW", "CROSSBOW" -> EnchantmentData.Type.BOW;
            default -> EnchantmentData.Type.ALL;
        };
    }
    //#else
    /** The "enchantable/..." tag of the items it goes on says what 1.7.10's enchantment type said. */
    private static EnchantmentData.Type type(Holder<Enchantment> holder) {
        final String tag = holder.value()
            .getSupportedItems()
            .unwrapKey()
            .map(key -> key.location().getPath())
            .orElse("");

        return switch (tag.substring(tag.lastIndexOf('/') + 1)) {
            case "armor", "equippable" -> EnchantmentData.Type.ARMOR;
            case "foot_armor" -> EnchantmentData.Type.ARMOR_FEET;
            case "leg_armor" -> EnchantmentData.Type.ARMOR_LEGS;
            case "chest_armor" -> EnchantmentData.Type.ARMOR_TORSO;
            case "head_armor" -> EnchantmentData.Type.ARMOR_HEAD;
            case "weapon", "sword", "sharp_weapon", "melee_weapon", "fire_aspect", "mace", "trident", "lunge", "spear",
                "sweeping" -> EnchantmentData.Type.WEAPON;
            case "mining", "mining_loot" -> EnchantmentData.Type.DIGGER;
            case "fishing" -> EnchantmentData.Type.FISHING_ROD;
            case "durability" -> EnchantmentData.Type.BREAKABLE;
            case "bow", "crossbow" -> EnchantmentData.Type.BOW;
            default -> EnchantmentData.Type.ALL;
        };
    }
    //#endif
    //#if >=26.3
    /**
     * Ticks the item burns for. Since 26.3 the number sits in a data file that only the server loads, so it is read
     * from the game's own data: a plain number, or a base time divided by the furnace's speed.
     */
    static int burnTime(ItemStack stack) {
        final var fuel = stack.get(DataComponents.COOKING_FUEL);
        if (fuel == null) return 0;

        final ResolvableInt time = fuel.burnTime();
        if (time instanceof ResolvableInt.Constant constant) return constant.value();
        if (!(time instanceof ResolvableInt.Reference reference)) return 0;

        final Identifier key = reference.key().identifier();
        final Identifier file = Identifier.fromNamespaceAndPath(
            key.getNamespace(),
            "context_int_provider/" + key.getPath() + ".json");

        // Another world can have other data.
        final Object level = Minecraft.getInstance().level;
        if (burnTimesLevel.get() != level) {
            BURN_TIMES.clear();
            burnTimesLevel = new java.lang.ref.WeakReference<>(level);
        }

        return BURN_TIMES.computeIfAbsent(file, ItemData::readBurnTime);
    }

    private static java.lang.ref.WeakReference<Object> burnTimesLevel = new java.lang.ref.WeakReference<>(null);

    private static final java.util.Map<Identifier, Integer> BURN_TIMES = new java.util.HashMap<>();

    private static int readBurnTime(Identifier file) {
        try {
            // A single player world has every mod's data; otherwise only the game's own can be read.
            final var server = Minecraft.getInstance().getSingleplayerServer();
            if (server != null) {
                final var resource = server.getResourceManager().getResource(file);
                if (resource.isPresent()) {
                    try (InputStream stream = resource.get().open()) {
                        return base(stream);
                    }
                }
            }

            final var vanilla = ServerPacksSource.createVanillaPackSource()
                .fullResources()
                .getResource(PackType.SERVER_DATA, file);
            if (vanilla == null) return 0;

            try (InputStream stream = vanilla.get()) {
                return base(stream);
            }
        } catch (Exception e) {
            return 0;
        }
    }

    private static int base(InputStream stream) throws java.io.IOException {
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JsonElement value = JsonParser.parseReader(reader);

            while (value != null && value.isJsonObject()) {
                final var object = value.getAsJsonObject();
                value = object.has("value") ? object.get("value") : object.get("left");
            }
            return value != null && value.isJsonPrimitive() ? value.getAsInt() : 0;
        }
    }
    //#endif
}
