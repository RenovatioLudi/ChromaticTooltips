package gtnhqol.chromatictooltips.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;

import gtnhqol.chromatictooltips.core.component.ITooltipComponent;
import gtnhqol.chromatictooltips.core.component.InlineComponent;
import gtnhqol.chromatictooltips.core.component.ParagraphComponent;
import gtnhqol.chromatictooltips.core.component.SpaceComponent;
import gtnhqol.chromatictooltips.core.component.TextComponent;

/** A list of tooltip lines: legacy strings and components (api/TooltipLines). */
public class TooltipLines {

    public static final String ALT_MODIFIER = "§!alt";
    public static final String CTRL_MODIFIER = "§!ctrl";
    public static final String SHIFT_MODIFIER = "§!shift";

    protected static final String HEADER_SUFFIX = "§h";
    protected static final int HEADER_SPACING = 4;

    protected final List<Object> textLines = new ArrayList<>();
    protected final EnumSet<TooltipModifier> supportedModifiers = EnumSet.noneOf(TooltipModifier.class);

    public TooltipLines() {}

    public TooltipLines(Object... components) {
        lines(Arrays.asList(components));
    }

    public TooltipLines(List<?> lines) {
        lines(lines);
    }

    public TooltipLines header(String line) {
        this.textLines.add(line + HEADER_SUFFIX);
        return this;
    }

    public TooltipLines line(ITooltipComponent line) {
        this.textLines.add(line);
        return this;
    }

    public TooltipLines line(String line) {
        this.textLines.add(line);
        return this;
    }

    public TooltipLines lines(List<?> lines) {
        if (lines == null) return this;

        for (Object line : lines) {
            if (line instanceof TooltipLines tl) {
                this.textLines.addAll(tl.textLines);
                this.supportedModifiers.addAll(tl.supportedModifiers);
            } else if (line instanceof String str) {
                this.textLines.addAll(Arrays.asList(str.split("\n")));
            } else if (line != null) {
                this.textLines.add(line);
            }
        }

        return this;
    }

    public TooltipLines supports(TooltipModifier... modifiers) {
        Collections.addAll(this.supportedModifiers, modifiers);
        return this;
    }

    public TooltipLines paragraph() {
        this.textLines.add("");
        return this;
    }

    public TooltipLines divider() {
        this.textLines.add("§7---§r");
        return this;
    }

    public List<ITooltipComponent> build(TooltipContext context) {
        final List<ITooltipComponent> results = new ArrayList<>();
        final List<Object> list = new ArrayList<>(this.textLines);
        for (var listener : TooltipRegistry.lineListeners) {
            listener.accept(context.getTarget(), list);
        }

        for (Object line : list) {
            if (line instanceof ITooltipComponent component) {
                results.add(component);
            } else if ("".equals(line)) {
                results.add(new ParagraphComponent());
            } else if (line instanceof String str && !TextUtil.isBlacklistedLine(str)) {
                final Map.Entry<Matcher, TooltipRegistry.LineConverter> converter = TooltipRegistry
                    .getLineConverter(str);

                if (converter != null) {
                    final ITooltipComponent converted = converter.getValue().convert(converter.getKey(), context);
                    if (converted != null) {
                        results.add(converted);
                    }
                } else if (str.endsWith(HEADER_SUFFIX)) {
                    results.add(buildTextLine(str.substring(0, str.length() - HEADER_SUFFIX.length()), HEADER_SPACING));
                } else {
                    results.add(buildTextLine(str, TooltipFontContext.DEFAULT_SPACING));
                }
            }
        }

        while (!results.isEmpty() && results.get(0) instanceof SpaceComponent) {
            results.remove(0);
        }

        while (!results.isEmpty() && results.get(results.size() - 1) instanceof SpaceComponent) {
            results.remove(results.size() - 1);
        }

        for (TooltipModifier modifier : this.supportedModifiers) {
            context.supportModifiers(modifier);
        }

        return results;
    }

    protected static ITooltipComponent buildTextLine(String str, int spacing) {
        final String colored = TextUtil.applyBaseColorIfAbsent(str, TextUtil.BASE_COLOR);
        final List<ITooltipComponent> inlineRow = new ArrayList<>();
        final StringBuilder buffer = new StringBuilder();
        int i = 0;

        while (i < colored.length()) {
            final char c = colored.charAt(i);

            if (c == '§' && i + 1 < colored.length()
                && (colored.charAt(i + 1) == 'z' || colored.charAt(i + 1) == 'Z')) {
                final char openMark = colored.charAt(i + 1);
                final char closeMark = openMark == 'z' ? 'Z' : 'z';
                final int close = colored.indexOf("§" + closeMark, i + 2);

                if (close > i + 2 && isDigits(colored, i + 2, close)) {
                    final String token = colored.substring(i, close + 2);
                    final ITooltipComponent tokenComponent = TooltipHandler.getTooltipComponent(token);

                    if (tokenComponent != null) {
                        if (buffer.length() > 0) {
                            inlineRow.add(new TextComponent(buffer.toString(), spacing));
                            buffer.setLength(0);
                        }

                        inlineRow.add(tokenComponent);
                        i = close + 2;
                        continue;
                    }
                }
            }

            buffer.append(c);
            i++;
        }

        if (inlineRow.isEmpty()) {
            return new TextComponent(colored, spacing);
        }

        if (buffer.length() > 0) {
            inlineRow.add(new TextComponent(buffer.toString(), spacing));
        }

        return inlineRow.size() == 1 ? inlineRow.get(0)
            : new InlineComponent(Collections.singletonList(inlineRow), 0, 0);
    }

    private static boolean isDigits(String str, int from, int to) {
        for (int i = from; i < to; i++) {
            if (!Character.isDigit(str.charAt(i))) return false;
        }
        return true;
    }

    public boolean isEmpty() {
        return this.textLines.isEmpty();
    }

    public int size() {
        return this.textLines.size();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof TooltipLines other) || this.textLines.size() != other.textLines.size()) return false;

        for (int i = 0; i < this.textLines.size(); i++) {
            final Object a = this.textLines.get(i);
            final Object b = other.textLines.get(i);
            if (!Objects.equals(a, b) && !String.valueOf(a).equals(String.valueOf(b))) return false;
        }

        return true;
    }

    @Override
    public int hashCode() {
        return this.textLines.size();
    }
}
