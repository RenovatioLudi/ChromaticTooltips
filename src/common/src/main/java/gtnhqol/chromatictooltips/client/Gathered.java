package gtnhqol.chromatictooltips.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

import com.mojang.datafixers.util.Either;

import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/**
 * Forge and NeoForge wrap long tooltip lines to fit the screen before anything can draw them. The style decides
 * the width here, so the lines are kept as they were before that.
 */
public final class Gathered {

    /** A screen may ask for several tooltips in a frame and draw only one of them. */
    private static final int KEPT = 8;

    private static final Deque<List<Either<FormattedText, TooltipComponent>>> RECENT = new ArrayDeque<>();

    private Gathered() {}

    /** At the end of a frame: an older list must not lend its colors to a later tooltip with the same text. */
    static void clear() {
        RECENT.clear();
    }

    public static void remember(List<Either<FormattedText, TooltipComponent>> elements) {
        RECENT.addFirst(new ArrayList<>(elements));
        if (RECENT.size() > KEPT) RECENT.removeLast();
    }

    /**
     * The unwrapped form of the lines (legacy strings and other parts), or null when none of the remembered lists
     * holds the same text.
     */
    static List<Object> unwrap(List<Object> lines) {
        if (RECENT.isEmpty()) return null;

        final String text = flatten(lines);

        for (var elements : RECENT) {
            final Iterator<Object> parts = lines.stream().filter(line -> !(line instanceof String)).iterator();
            final List<Object> result = new ArrayList<>(elements.size());
            boolean complete = true;

            for (var element : elements) {
                final String line = element.left().map(LegacyText::fromText).orElse(null);

                if (line != null) {
                    result.add(line);
                } else if (parts.hasNext()) {
                    result.add(parts.next());
                } else {
                    complete = false;
                    break;
                }
            }

            if (complete && !parts.hasNext() && !result.isEmpty() && flatten(result).equals(text)) {
                return result;
            }
        }

        return null;
    }

    /** The letters alone: wrapping only moves line breaks and drops spaces. */
    private static String flatten(List<Object> lines) {
        final StringBuilder text = new StringBuilder();

        for (Object line : lines) {
            if (line instanceof String str) {
                Tooltips.plain(str).codePoints().filter(c -> !Character.isWhitespace(c)).forEach(text::appendCodePoint);
            } else {
                text.append('\0');
            }
        }

        return text.toString();
    }
}
