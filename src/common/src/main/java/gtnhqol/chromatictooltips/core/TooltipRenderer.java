package gtnhqol.chromatictooltips.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import gtnhqol.chromatictooltips.core.component.ITooltipComponent;
import gtnhqol.chromatictooltips.core.component.SectionBox;
import gtnhqol.chromatictooltips.core.component.SectionComponent;
import gtnhqol.chromatictooltips.core.component.SpaceComponent;
import gtnhqol.chromatictooltips.core.component.TextComponent;

/** One style from a theme file: decides which targets it is for, pages and draws them (TooltipRenderer). */
public class TooltipRenderer {

    protected final Map<String, SectionBox> sectionBoxCache = new HashMap<>();
    protected final Map<String, SpaceComponent> spacingCache = new HashMap<>();
    protected final Map<String, EnumSet<TooltipModifier>> tooltipModifierCache = new HashMap<>();
    protected final Map<String, EnricherPlace> enricherPlaceCache = new HashMap<>();

    protected int mainAxisOffset = 6;
    protected int crossAxisOffset = -18;
    protected int maxWidth = Integer.MAX_VALUE;
    protected final SectionBox navigationBox;
    protected final SectionBox tooltipBox;

    protected final Predicate<TooltipTarget> filter;
    protected final TooltipStyle tooltipStyle;

    public TooltipRenderer(TooltipStyle style) {
        this.filter = ItemStackFilterParser.parse(style.getAsString("filter", ""));
        this.maxWidth = style.getAsInt("maxWidth", this.maxWidth);
        this.navigationBox = new SectionBox(style.getAsStyle("navigation"));
        this.tooltipBox = new SectionBox(style);
        this.tooltipStyle = style;

        if (!style.containsKey("divider")) {
            this.spacingCache.put("divider", new SpaceComponent(new TooltipStyle(createDefaultDivider())));
        }

        final int[] offset = style.getAsProperty(
            "offset",
            new String[][] { { "main" }, { "cross" } },
            new int[] { this.mainAxisOffset, this.crossAxisOffset });

        this.mainAxisOffset = offset[0];
        this.crossAxisOffset = offset[1];

        generateEnricherCaches();
    }

    public int getMainAxisOffset() {
        return this.mainAxisOffset;
    }

    public int getCrossAxisOffset() {
        return this.crossAxisOffset;
    }

    protected JsonObject createDefaultDivider() {
        final JsonObject dividerStyle = new JsonObject();
        final JsonObject decorator = new JsonObject();

        decorator.addProperty("type", "background");
        decorator.addProperty("color", "0xFFFFFFFF");
        decorator.addProperty("alignBlock", "center");
        decorator.addProperty("height", 1);
        dividerStyle.add("decorator", decorator);
        dividerStyle.addProperty("height", 10);

        return dividerStyle;
    }

    protected void generateEnricherCaches() {
        final JsonObject sections = this.tooltipStyle.getAsJsonObject("sections", new JsonObject());

        for (Map.Entry<String, JsonElement> entry : sections.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                continue;
            }

            final String sectionId = entry.getKey();
            final JsonObject section = entry.getValue().getAsJsonObject();

            if (section.has("modes")) {
                final EnumSet<TooltipModifier> values = EnumSet.noneOf(TooltipModifier.class);

                for (JsonElement modeElement : section.getAsJsonArray("modes")) {
                    final String mode = modeElement.getAsString();
                    if (mode != null && !mode.isEmpty()) {
                        values.add(TooltipModifier.fromString(mode));
                    }
                }

                this.tooltipModifierCache.put(sectionId, values);
            }

            if (section.has("place")) {
                this.enricherPlaceCache
                    .put(sectionId, EnricherPlace.fromString(section.get("place").getAsString()));
            }
        }
    }

    public boolean matches(TooltipTarget target) {
        return this.filter == null || this.filter.test(target);
    }

    public TooltipStyle getStyle() {
        return this.tooltipStyle;
    }

    public EnumSet<TooltipModifier> getEnricherModes(String enricherId, EnumSet<TooltipModifier> defaultModes) {
        return this.tooltipModifierCache.getOrDefault(enricherId, defaultModes);
    }

    public EnricherPlace getEnricherPlace(String enricherId, EnricherPlace defaultPlace) {
        return this.enricherPlaceCache.getOrDefault(enricherId, defaultPlace);
    }

    public SectionBox getSectionBox(String path) {
        return this.sectionBoxCache.computeIfAbsent(path, p -> {
            try {
                return new SectionBox(this.tooltipStyle.getAsStyle(p));
            } catch (RuntimeException | StackOverflowError e) {
                Env.warn.accept("Ignoring the broken style '" + p + "': " + e);
                return new SectionBox(new TooltipStyle());
            }
        });
    }

    public SpaceComponent getSpacing(String path) {
        return this.spacingCache.computeIfAbsent(path, p -> {
            try {
                return new SpaceComponent(this.tooltipStyle.getAsStyle(p));
            } catch (RuntimeException | StackOverflowError e) {
                Env.warn.accept("Ignoring the broken style '" + p + "': " + e);
                return new SpaceComponent(new TooltipStyle());
            }
        });
    }

    protected List<ITooltipComponent> prepareComponents(List<SectionComponent> components) {
        final List<ITooltipComponent> result = new ArrayList<>(components);

        if (result.size() > 1 && getSpacing("hr").getHeight() > 0) {
            result.add(1, getSpacing("hr"));
        }

        return result;
    }

    protected List<SectionComponent> paginateComponents(TooltipContext context, SectionComponent component,
        int maxWidth, int maxHeight) {
        maxWidth = Math.max(
            Math.min(Config.maxWidth == 0 ? this.maxWidth : Math.max(50, Config.maxWidth), maxWidth),
            this.tooltipBox.getMinWidth());
        maxHeight = Math.max(maxHeight, this.tooltipBox.getMinHeight());

        final List<SectionComponent> pages = new ArrayList<>();
        final int paginationHeight = this.navigationBox.getBlock() + TooltipFontContext.getFontHeight()
            - TooltipFontContext.DEFAULT_SPACING;
        ITooltipComponent[] split = component.paginate(context, maxWidth, maxHeight);
        final SectionComponent firstPage = (SectionComponent) split[0];

        if (split.length == 1) {
            return Collections.singletonList(firstPage);
        }

        maxHeight = Math.max(0, maxHeight - paginationHeight);

        while (component != null) {
            split = component.paginate(context, maxWidth, maxHeight);
            pages.add((SectionComponent) split[0]);

            if (split.length > 1) {
                component = (SectionComponent) split[1];
            } else {
                component = null;
            }
        }

        return pages;
    }

    protected void addNavigation(SectionComponent component, int currentPage, int totalPages) {
        final String nextKey = Env.nextPageKey.get();
        final String previousKey = Env.previousPageKey.get();
        String text = "";

        if (!nextKey.isEmpty() && !previousKey.isEmpty()) {
            text = TextUtil.translate("navigation.page", currentPage, totalPages, nextKey, previousKey);
        } else if (!nextKey.isEmpty()) {
            text = TextUtil.translate("navigation.page.next_only", currentPage, totalPages, nextKey);
        } else if (!previousKey.isEmpty()) {
            text = TextUtil.translate("navigation.page.previous_only", currentPage, totalPages, previousKey);
        }

        if (!text.isEmpty()) {
            component.clearPendingComponent();
            component.addComponent(
                new SectionComponent(
                    "navigation",
                    this.navigationBox,
                    Collections.singletonList(new TextComponent(text))));
        }
    }

    public List<SectionComponent> paginateTooltip(TooltipContext context) {
        final SectionComponent section = new SectionComponent(
            "page",
            this.tooltipBox,
            prepareComponents(context.getSections()));

        final int scaleFactor = context.getScaleFactor();
        final List<SectionComponent> pagedComponents = paginateComponents(
            context,
            section,
            (int) Math.ceil(Env.screen.framebufferWidth() / (float) scaleFactor),
            (int) Math.ceil(Env.screen.framebufferHeight() / (float) scaleFactor));

        if (pagedComponents.size() > 1) {
            for (int i = 0; i < pagedComponents.size(); i++) {
                addNavigation(pagedComponents.get(i), i + 1, pagedComponents.size());
            }
        }

        return pagedComponents;
    }

    public void draw(TooltipContext context, int x, int y) {
        final SectionComponent section = context.getActivePageComponent();

        if (section != null && !section.isEmpty()) {
            final float scaleShift = (float) context.getScaleFactor() / Env.screen.guiScale();

            context.updatePalette();
            Env.canvas.push();

            if (scaleShift != 1.0f) {
                Env.canvas.translate(x, y);
                Env.canvas.scale(scaleShift, scaleShift);
                section.draw(0, 0, section.getWidth(), context);
            } else {
                section.draw(x, y, section.getWidth(), context);
            }

            Env.canvas.pop();
        }
    }
}
