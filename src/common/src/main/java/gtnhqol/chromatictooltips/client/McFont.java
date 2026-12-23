package gtnhqol.chromatictooltips.client;

import java.util.ArrayList;
import java.util.List;

import gtnhqol.chromatictooltips.core.Env;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

/** Text measurement with the game's font. */
public final class McFont implements Env.Font {

    @Override
    public int stringWidth(String text) {
        return Minecraft.getInstance().font.width(LegacyText.component(text));
    }

    @Override
    public List<String> wrap(String text, int width) {
        final List<String> lines = new ArrayList<>();

        for (FormattedText part : Minecraft.getInstance().font.getSplitter()
            .splitLines(LegacyText.component(text), width, Style.EMPTY)) {
            final String line = LegacyText.fromText(part);
            //#if >=26.4
            lines.add(line == null ? part.getString(Integer.MAX_VALUE) : line);
            //#else
            lines.add(line == null ? part.getString() : line);
            //#endif
        }

        if (lines.isEmpty()) {
            lines.add("");
        }
        return lines;
    }
}
