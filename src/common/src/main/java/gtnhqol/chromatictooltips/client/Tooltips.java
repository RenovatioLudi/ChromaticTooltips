package gtnhqol.chromatictooltips.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import gtnhqol.chromatictooltips.ChromaticTooltips;
import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.EnchantmentData;
import gtnhqol.chromatictooltips.core.ItemStats;
import gtnhqol.chromatictooltips.core.TooltipHandler;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipRequest;
import gtnhqol.chromatictooltips.core.TooltipTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
//#if <=1.20.1
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
//#endif

/** Turns a tooltip the game is about to draw into a request for the layout code. */
public final class Tooltips {

    private static final Pattern CODES = Pattern.compile("§#[0-9a-fA-F]{6}|§.");
    private static final Set<String> ADVANCED_KEYS = Set.of("item.durability", "item.nbt_tags", "item.components");

    /** Filled in by the recipe viewer plugin: the item and the fluid it shows under the mouse. */
    public static Supplier<ItemStack> viewerItem = () -> ItemStack.EMPTY;
    public static Supplier<FluidTarget> viewerFluid = () -> null;

    private static java.lang.reflect.Field textField;
    private static boolean failed = false;
    /** Set for the rest of the frame once a tooltip was left to the game, which may draw further ones inside it. */
    private static boolean leftToGame = false;

    private Tooltips() {}

    public static Screen screen() {
        //#if <=26.1.2
        return Minecraft.getInstance().screen;
        //#else
        return Minecraft.getInstance().gui.screen();
        //#endif
    }

    /**
     * @param stack the item the tooltip is for, or null. When verify is set the stack is only a guess (the hovered
     *              slot) and counts only if the first line is its name.
     * @return true when the vanilla tooltip must not be drawn.
     */
    public static boolean intercept(List<ClientTooltipComponent> parts, ItemStack stack, boolean verify) {
        // A part of our own tooltip may draw a small tooltip of its own (a bundle's selected item).
        if (screen() == null || parts.isEmpty() || McCanvas.INSTANCE.isDrawing() || leftToGame) return false;

        try {
            if (rightToLeft(parts)) {
                leftToGame = true;
                return false;
            }
            leftToGame = !TooltipHandler.drawHoveringText(request(parts, stack, verify));
            return !leftToGame;
        } catch (Exception | StackOverflowError | LinkageError e) {
            if (!failed) {
                failed = true;
                ChromaticTooltips.LOGGER.error("Cannot restyle a tooltip, leaving it as it is", e);
            }
            leftToGame = true;
            return false;
        }
    }

    private static final String ICEBERG = "com.anthonyhilyard.iceberg.util.Tooltips";
    private static final boolean HAS_ICEBERG = hasClass(ICEBERG);

    /**
     * Whether Iceberg is measuring or drawing this tooltip for another mod, as it does for Equipment Compare's items side
     * by side. Their boxes are measured for the game's look, and restyled only one of them would be left.
     */
    public static boolean laidOutElsewhere() {
        if (!HAS_ICEBERG) return false;

        final String method = StackWalker.getInstance().walk(frames -> frames.limit(40)
            .filter(frame -> frame.getClassName().equals(ICEBERG)).map(StackWalker.StackFrame::getMethodName)
            .findFirst().orElse(null));
        if (method == null) return false;

        // The comparisons are drawn in one go, the hovered item with them. Measuring alone draws nothing.
        if (!method.equals("calculateRect")) leftToGame = true;
        return true;
    }

    private static boolean hasClass(String name) {
        try {
            Class.forName(name, false, Tooltips.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /** Whether the first line is the name of the stack. */
    public static boolean names(List<ClientTooltipComponent> parts, ItemStack stack) {
        if (parts.isEmpty() || stack.isEmpty()) return false;

        try {
            return isName(legacyOf(parts.get(0)), stack, Screen.getTooltipFromItem(Minecraft.getInstance(), stack));
        } catch (Exception | StackOverflowError | LinkageError e) {
            return false;
        }
    }

    /**
     * The game hands over lines already in the order they are drawn in, and drawing such a line again would turn
     * Hebrew or Arabic around, so these tooltips are left to the game.
     */
    private static boolean rightToLeft(List<ClientTooltipComponent> parts) throws ReflectiveOperationException {
        for (ClientTooltipComponent part : parts) {
            final String text = legacyOf(part);

            if (text != null && text.codePoints().map(Character::getDirectionality).anyMatch(
                direction -> direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT
                    || direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC)) {
                return true;
            }
        }
        return false;
    }

    /** Called after the screen was drawn. */
    public static void endFrame() {
        leftToGame = false;
        Gathered.clear();
    }

    private static TooltipRequest request(List<ClientTooltipComponent> parts, ItemStack stack, boolean verify)
        throws ReflectiveOperationException {
        List<Object> lines = new ArrayList<>(parts.size());

        for (ClientTooltipComponent part : parts) {
            final String text = legacyOf(part);
            lines.add(text != null ? text : new PartComponent(part));
        }

        final List<Object> unwrapped = Gathered.unwrap(lines);
        if (unwrapped != null) {
            lines = unwrapped;
        }

        if (stack != null && !stack.isEmpty()) {
            final List<Component> built = Screen.getTooltipFromItem(Minecraft.getInstance(), stack);
            final boolean named = isName(textOf(lines.get(0)), stack, built);

            if (named || !verify) {
                return itemRequest(lines, stack, named, built);
            }
        }

        // What a recipe viewer lists is not in a slot, and its tooltips do not always say which item they are for.
        if (verify || stack == null || stack.isEmpty()) {
            final ItemStack listed = viewerItem.get();

            if (!listed.isEmpty()) {
                final List<Component> built = Screen.getTooltipFromItem(Minecraft.getInstance(), listed);

                if (isName(textOf(lines.get(0)), listed, built)) {
                    return itemRequest(lines, listed, true, built);
                }
            }

            final FluidTarget fluid = viewerFluid.get();

            if (fluid != null && lines.get(0) instanceof String first && plain(first).equals(fluid.name())) {
                return fluidRequest(lines, fluid);
            }
        }

        return new TooltipRequest(null, TooltipTarget.EMPTY, new TooltipLines(lines), null);
    }

    /** A line without any formatting codes, those the game does not know included. */
    static String plain(String line) {
        return CODES.matcher(line).replaceAll("");
    }

    private static String legacy(FormattedText text) {
        final String line = LegacyText.fromText(text);
        final Component component = text instanceof Component c ? c : null;
        if (component == null) return line != null ? line : "";
        if (line == null) return component.getString();
        // An empty line with a style of its own, such as a blank lore line, keeps its codes: GTNH gives it a whole
        // row, and only a bare "" the small gap between paragraphs.
        return line.isEmpty() ? LegacyText.codesOf(component.getStyle()) : line;
    }

    /** The letters of a line, whatever its font; null for a picture. */
    private static String textOf(Object line) {
        if (line instanceof String text) return text;
        return line instanceof PartComponent part ? part.text() : null;
    }

    private static boolean isName(String line, ItemStack stack, List<Component> built) {
        if (line == null) return false;

        final String first = plain(line);
        final String name = plain(stack.getHoverName().getString());

        return first.equals(name) || first.startsWith(name + " ")
            || !built.isEmpty() && first.equals(plain(legacy(built.get(0))));
    }

    /** A line of the game's own that the original never shows: the id, data counts, durability and map number. */
    private static boolean isHidden(Component line, ItemStack stack) {
        //#if <=1.20.1
        if (stack.is(Items.FILLED_MAP) && line.getString().equals("#" + MapItem.getMapId(stack))) return true;
        //#endif
        if (line.getContents() instanceof TranslatableContents translated) {
            final String key = translated.getKey();
            if (key.equals("filled_map.id")) return true;
            if (Minecraft.getInstance().options.advancedItemTooltips && ADVANCED_KEYS.contains(key)) return true;
        }

        return Minecraft.getInstance().options.advancedItemTooltips
            && line.getString().equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    private static TooltipRequest fluidRequest(List<Object> lines, FluidTarget fluid) {
        final List<Object> rest = new ArrayList<>(lines.subList(1, lines.size()));
        removeModName(rest, fluid.modName());
        // The viewer's own id line: with F3+H the mod section shows the id.
        if (Minecraft.getInstance().options.advancedItemTooltips && Config.modInfo.isEnabled()) {
            rest.removeIf(line -> line instanceof String text && plain(text).equals(fluid.registryName()));
        }
        return new TooltipRequest(null, fluid, new TooltipLines(rest), null);
    }

    /**
     * The mod name has its own section, so the one a recipe viewer adds is dropped. As in GTNH, turning the
     * section off leaves no mod name at all.
     */
    private static void removeModName(List<Object> lines, String modName) {
        // The creative search's tab line can spell the same and stays: it is blue, where a recipe viewer's is italic.
        lines.removeIf(line -> line instanceof String text && plain(text).equals(modName)
            && (text.contains("§o") || !text.contains("§9")));
    }

    /**
     * Splits the lines into the item's own (what the game builds for the stack, pictures included) and those the
     * screen or other mods put around them. Attribute, enchantment and unbreakable lines become data for their
     * sections instead.
     */
    private static TooltipRequest itemRequest(List<Object> lines, ItemStack stack, boolean named,
        List<Component> built) {
        final String name = named && lines.get(0) instanceof String first ? first
            : built.isEmpty() ? legacy(stack.getHoverName()) : legacy(built.get(0));

        final List<String> own = new ArrayList<>();
        final List<String> hidden = new ArrayList<>();
        final List<ItemData.Enchanted> enchanted = new ArrayList<>(ItemData.enchantments(stack));
        final List<ItemStats.Modifier> modifiers = new ArrayList<>();
        final List<EnchantmentData> enchantments = new ArrayList<>();
        boolean unbreakable = false;
        boolean inModifiers = false;

        for (int i = 1; i < built.size(); i++) {
            final Component component = built.get(i);
            final String line = legacy(component);
            final String text = plain(line);
            final TranslatableContents header = ItemData.translated(component, "item.modifiers.");
            // NeoForge lists what a merged line is made of below it, when Shift is held; the line has the total.
            if (inModifiers && text.startsWith(" \u2507 ")) {
                hidden.add(text);
                continue;
            }
            final TranslatableContents attribute = inModifiers ? ItemData.attributeLine(component) : null;
            final ItemStats.Modifier modifier = attribute == null ? null : ItemData.modifier(attribute);

            if (header != null) {
                inModifiers = true;
                hidden.add(text);
                // The empty line the game puts above the block goes with it.
                if (!own.isEmpty() && own.get(own.size() - 1).isEmpty()) {
                    hidden.add(own.remove(own.size() - 1));
                }
                continue;
            }

            if (modifier != null) {
                if (!modifiers.contains(modifier)) modifiers.add(modifier);
                hidden.add(text);
                continue;
            }
            // An attribute line without a number stays a line, and the block goes on.
            if (attribute == null) inModifiers = false;

            final ItemData.Enchanted enchantment = find(enchanted, component.getString());

            if (enchantment != null) {
                enchanted.remove(enchantment);
                enchantments.add(enchantment.data());
                hidden.add(text);
            } else if (ItemData.translated(component, "item.unbreakable") != null) {
                unbreakable = true;
                hidden.add(text);
            } else if (isHidden(component, stack)) {
                hidden.add(text);
            } else {
                own.add(line);
            }
        }

        final List<String> left = new ArrayList<>(own.stream().map(Tooltips::plain).toList());
        final List<String> raw = new ArrayList<>(own);
        final List<Object> information = new ArrayList<>();
        final List<Object> context = new ArrayList<>();

        for (int i = named ? 1 : 0; i < lines.size(); i++) {
            final Object line = lines.get(i);

            if (!(line instanceof String text)) {
                information.add(line);
                continue;
            }

            final String plain = plain(text);
            final int index = left.indexOf(plain);

            if (index >= 0) {
                left.remove(index);
                // The item's own string still has the codes the game drops while drawing.
                information.add(raw.remove(index));
            } else if (!hidden.remove(plain)) {
                context.add(text);
            }
        }

        final ItemTarget target = new ItemTarget(
            stack,
            name,
            information,
            new ItemTarget.Parts(modifiers, unbreakable, enchantments));
        removeModName(context, target.modName());
        // NEI adds its line while the game builds the tooltip, so it counts as the item's own. Only a blue
        // italic one goes, since an item's lore may spell the same word.
        final String modName = target.modName();
        information.removeIf(line -> line instanceof String text && text.contains("§9") && text.contains("§o")
            && plain(text).equals(modName));

        return new TooltipRequest(null, target, new TooltipLines(context), null);
    }

    private static ItemData.Enchanted find(List<ItemData.Enchanted> enchanted, String line) {
        for (ItemData.Enchanted candidate : enchanted) {
            if (candidate.line().equals(line)) return candidate;
        }
        return null;
    }

    /** The legacy string of a plain text line, or null for any other part. */
    private static String legacyOf(ClientTooltipComponent part) throws ReflectiveOperationException {
        if (part.getClass() != ClientTextTooltip.class) return null;

        return LegacyText.fromSequence(sequenceOf(part));
    }

    static FormattedCharSequence sequenceOf(ClientTooltipComponent part) throws ReflectiveOperationException {
        if (textField == null) {
            // By type, so it works whatever the runtime calls the field.
            for (var field : ClientTextTooltip.class.getDeclaredFields()) {
                if (field.getType() == FormattedCharSequence.class) {
                    field.setAccessible(true);
                    textField = field;
                    break;
                }
            }
        }

        return (FormattedCharSequence) textField.get(part);
    }
}
