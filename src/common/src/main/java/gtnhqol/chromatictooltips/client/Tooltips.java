package gtnhqol.chromatictooltips.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import gtnhqol.chromatictooltips.ChromaticTooltips;
import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipHandler;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipRequest;
import gtnhqol.chromatictooltips.core.TooltipTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** Turns a tooltip the game is about to draw into a request for the layout code. */
public final class Tooltips {

    private static java.lang.reflect.Field textField;
    private static boolean failed = false;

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
        if (screen() == null || parts.isEmpty()) return false;

        try {
            TooltipHandler.drawHoveringText(request(parts, stack, verify));
            return true;
        } catch (Exception | StackOverflowError | LinkageError e) {
            if (!failed) {
                failed = true;
                ChromaticTooltips.LOGGER.error("Cannot restyle a tooltip, leaving it as it is", e);
            }
            return false;
        }
    }

    private static TooltipRequest request(List<ClientTooltipComponent> parts, ItemStack stack, boolean verify)
        throws ReflectiveOperationException {
        final List<Object> lines = new ArrayList<>(parts.size());

        for (ClientTooltipComponent part : parts) {
            final String text = textOf(part);
            lines.add(text != null ? text : new PartComponent(part));
        }

        if (stack != null && !stack.isEmpty()) {
            final boolean named = lines.get(0) instanceof String first && sameText(first, stack);

            if (named || !verify) {
                return itemRequest(lines, stack, named);
            }
        }

        return new TooltipRequest(null, TooltipTarget.EMPTY, new TooltipLines(lines), null);
    }

    private static boolean sameText(String line, ItemStack stack) {
        return TextUtil.stripFormatting(line).equals(TextUtil.stripFormatting(stack.getHoverName().getString()));
    }

    /**
     * Splits the lines into the item's own (what the game builds for the stack) and those the screen or other
     * mods put around them.
     */
    private static TooltipRequest itemRequest(List<Object> lines, ItemStack stack, boolean named) {
        final List<String> own = new ArrayList<>();

        for (var line : Screen.getTooltipFromItem(Minecraft.getInstance(), stack)) {
            own.add(Objects.toString(LegacyText.fromText(line), line.getString()));
        }

        final String name = named ? (String) lines.get(0)
            : own.isEmpty() ? Objects.toString(LegacyText.fromText(stack.getHoverName()), "") : own.get(0);
        if (!own.isEmpty()) own.remove(0);

        final List<String> left = new ArrayList<>(own.stream().map(TextUtil::stripFormatting).toList());
        final List<Object> information = new ArrayList<>();
        final List<Object> context = new ArrayList<>();
        // What is left of a line of the item's that the loader wrapped.
        String rest = "";

        for (int i = named ? 1 : 0; i < lines.size(); i++) {
            final Object line = lines.get(i);

            if (!(line instanceof String text)) {
                context.add(line);
                continue;
            }

            final String plain = TextUtil.stripFormatting(text);

            if (!rest.isEmpty() && !plain.isEmpty() && rest.startsWith(plain)) {
                rest = rest.substring(plain.length()).stripLeading();
                information.add(text);
            } else if (left.remove(plain)) {
                information.add(text);
                rest = "";
            } else {
                final String whole = plain.isEmpty() ? null
                    : left.stream().filter(candidate -> candidate.startsWith(plain + " ")).findFirst().orElse(null);

                if (whole != null) {
                    left.remove(whole);
                    rest = whole.substring(plain.length()).stripLeading();
                    information.add(text);
                } else {
                    context.add(text);
                }
            }
        }

        return new TooltipRequest(null, new ItemTarget(stack, name, information), new TooltipLines(context), null);
    }

    /** The legacy string of a plain text line, or null for any other part. */
    private static String textOf(ClientTooltipComponent part) throws ReflectiveOperationException {
        if (part.getClass() != ClientTextTooltip.class) return null;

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

        return LegacyText.fromSequence((FormattedCharSequence) textField.get(part));
    }
}
