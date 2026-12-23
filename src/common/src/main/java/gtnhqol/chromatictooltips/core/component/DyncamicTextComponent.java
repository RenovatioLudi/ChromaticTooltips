package gtnhqol.chromatictooltips.core.component;

import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipFontContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class DyncamicTextComponent implements ITooltipComponent {

    protected final Supplier<String> handler;
    protected int maxWidth = Integer.MAX_VALUE;
    protected int lineIndex = 0;
    protected int endIndex = Integer.MAX_VALUE;
    protected int spacing = 2;

    protected DyncamicTextComponent(Supplier<String> handler, int lineIndex, int maxWidth, int spacing) {
        this.handler = handler;
        this.maxWidth = maxWidth;
        this.lineIndex = lineIndex;
        this.spacing = spacing;
    }

    private DyncamicTextComponent(Supplier<String> handler, int lineIndex, int endIndex, int maxWidth, int spacing) {
        this(handler, lineIndex, maxWidth, spacing);
        this.endIndex = endIndex;
    }

    public DyncamicTextComponent(Supplier<String> handler, int spacing) {
        this(handler, 0, Integer.MAX_VALUE, spacing);
    }

    public DyncamicTextComponent(Supplier<String> handler) {
        this(handler, TooltipFontContext.DEFAULT_SPACING);
    }

    @Override
    public int getWidth() {
        int width = 0;

        for (String line : generateLines(this.maxWidth)) {
            width = Math.max(width, TooltipFontContext.getStringWidth(line));
        }

        return width;
    }

    @Override
    public int getHeight() {
        final int count = Math.min(this.endIndex, generateLines(this.maxWidth).size()) - this.lineIndex;
        return Math.max(0, count) * TooltipFontContext.getFontHeight() - this.spacing;
    }

    @Override
    public int getSpacing() {
        return this.spacing;
    }

    public Supplier<String> getHandler() {
        return this.handler;
    }

    protected List<String> generateLines(int maxWidth) {
        final List<String> lines = new ArrayList<>();

        for (String line : this.handler.get()
            .split("\n")) {
            lines.addAll(TooltipFontContext.listFormattedStringToWidth(line, maxWidth));
        }

        return lines;
    }

    @Override
    public ITooltipComponent[] paginate(TooltipContext context, int maxWidth, int maxHeight) {
        final int linesPerPage = Math.max(1, maxHeight / TooltipFontContext.getFontHeight());
        final List<String> lines = generateLines(maxWidth);
        // A piece that already stops somewhere must keep stopping there when it is split again.
        final int size = Math.min(this.endIndex, lines.size());
        final int end = this.lineIndex + Math.min(linesPerPage, size - this.lineIndex);

        if (end >= size) {
            return new ITooltipComponent[] {
                new DyncamicTextComponent(this.handler, this.lineIndex, this.endIndex, maxWidth, this.spacing) };
        }

        // The original restarts both halves at the first line, which never ends once the text is longer than a page.
        return new ITooltipComponent[] {
            new DyncamicTextComponent(this.handler, this.lineIndex, end, maxWidth, this.spacing),
            new DyncamicTextComponent(this.handler, end, this.endIndex, maxWidth, this.spacing) };
    }

    @Override
    public void draw(int x, int y, int availableWidth, TooltipContext context) {
        final int lineHeight = TooltipFontContext.getFontHeight();
        final List<String> lines = generateLines(this.maxWidth);

        for (int i = this.lineIndex; i < Math.min(this.endIndex, lines.size()); i++) {
            TooltipFontContext
                .drawString(TextUtil.applyBaseColorIfAbsent(lines.get(i), TextUtil.BASE_COLOR), x, y);
            y += lineHeight;
        }

    }

    @Override
    public int hashCode() {
        return TextUtil.stripFormatting(this.handler.get())
            .hashCode();
    }

    @Override
    public boolean equals(Object obj) {

        if (obj instanceof DyncamicTextComponent other) {
            return TextUtil.stripFormatting(this.handler.get())
                .equals(TextUtil.stripFormatting(other.handler.get()));
        }

        return false;
    }

}
