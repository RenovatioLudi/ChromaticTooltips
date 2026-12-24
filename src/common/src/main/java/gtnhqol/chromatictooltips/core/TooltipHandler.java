package gtnhqol.chromatictooltips.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

import gtnhqol.chromatictooltips.core.component.ITooltipComponent;
import gtnhqol.chromatictooltips.core.component.SectionComponent;

/** The show delay, the rebuild throttle, the enricher pipeline and drawing the last request (TooltipHandler). */
public final class TooltipHandler {

    private static class TooltipCache {

        long lastFrameTime = -1;
        long lastUpdateTime = -1;
        TooltipContext context = null;
        TooltipRequest request = null;
        int hashCode = -1;

        void reset() {
            this.lastFrameTime = -1;
            this.lastUpdateTime = -1;
            this.context = null;
            this.request = null;
            this.hashCode = -1;
        }
    }

    private static final int MIN_FPS = 30;
    private static final int MAX_FPS = 60;

    private static final ComponentRegistry componentRegistry = new ComponentRegistry();
    private static final ThemeManager themeManager = new ThemeManager();

    private static final TooltipCache tooltipCache = new TooltipCache();
    private static long hoverStartTime = -1;
    private static boolean trackDelay = false;
    private static int[] lastMousePosition = null;
    private static boolean renderLastTooltip = false;
    /** The last tooltip that could not be drawn, which the game then shows its own way. */
    private static TooltipRequest failedRequest = null;

    private TooltipHandler() {}

    public static ThemeManager getThemeManager() {
        return themeManager;
    }

    public static void reload() {
        themeManager.reloadThemes();
        tooltipCache.reset();
        failedRequest = null;
    }

    /** The token that stands for the component inside a text line. */
    public static String getComponentId(ITooltipComponent component) {
        return componentRegistry.addTemporary(component);
    }

    public static String getPermanentId(ITooltipComponent component) {
        return componentRegistry.addPermanent(component);
    }

    public static ITooltipComponent getTooltipComponent(String line) {
        return componentRegistry.get(line);
    }

    private static int[] mouseOf(TooltipRequest request) {
        return request.mouse != null ? request.mouse : new int[] { Env.screen.mouseX(), Env.screen.mouseY() };
    }

    /** False when this tooltip cannot be drawn here, so that the game's own should show. */
    public static boolean drawHoveringText(TooltipRequest request) {
        if (request == null || !request.target.isItem() && !request.target.isFluid() && request.tooltip.isEmpty()) {
            return true;
        }

        if (failedRequest != null && request.sameSubjectAs(failedRequest)
            && request.tooltip.equals(failedRequest.tooltip)) {
            return false;
        }

        final long currentTime = Env.millis.getAsLong();

        if (Config.tooltipShowUpDelay > 0 && !handleTooltipShowDelay(request, currentTime)) {
            return true;
        }

        // FPS throttling
        if ((currentTime - tooltipCache.lastFrameTime) > 1_000 / MAX_FPS) {
            final int currentHash = metaHash();

            if (tooltipCache.context == null || !request.sameSubjectAs(tooltipCache.request)) {
                tooltipCache.lastUpdateTime = currentTime;
                tooltipCache.request = request.copy();
                tooltipCache.context = createSafely(request, null);
            } else if (tooltipCache.hashCode != currentHash
                || (currentTime - tooltipCache.lastUpdateTime) > 1_000 / MIN_FPS
                || !request.equivalentTo(tooltipCache.request)) {
                    tooltipCache.request = request.copy();
                    tooltipCache.lastUpdateTime = currentTime;
                    tooltipCache.context = createSafely(request, tooltipCache.context);
                }

            tooltipCache.hashCode = currentHash;
            tooltipCache.lastFrameTime = currentTime;
        }

        if (tooltipCache.context == null) {
            // It could not be built. Keep the delay timer running, or it would start again every frame.
            trackDelay = true;
            return false;
        }

        lastMousePosition = mouseOf(request);
        renderLastTooltip = true;
        return true;
    }

    private static TooltipContext createSafely(TooltipRequest request, TooltipContext previousContext) {
        try {
            return createTooltipContext(request, previousContext);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            recover("build", e);
            return null;
        }
    }

    private static final java.util.Set<String> reportedFailures = new java.util.HashSet<>();

    /** A tooltip is rebuilt many times a second, so each failure is logged once, and only so many of them. */
    private static void report(String message) {
        if (reportedFailures.size() < 20 && reportedFailures.add(message)) {
            Env.warn.accept(message);
        }
    }

    /** A bad theme or another mod must not take the game down from inside a frame. */
    private static void recover(String step, Throwable e) {
        TooltipFontContext.reset();
        gtnhqol.chromatictooltips.core.component.SectionComponent.resetSpacing();
        Env.canvas.unwind();

        report("Could not " + step + " the tooltip: " + e);
    }

    private static boolean handleTooltipShowDelay(TooltipRequest request, long currentTime) {
        if (hoverStartTime == -1) {
            hoverStartTime = currentTime;
        }

        if ((currentTime - hoverStartTime) < Config.tooltipShowUpDelay) {
            final int[] mouse = mouseOf(request);

            if (lastMousePosition != null
                && (mouse[0] != lastMousePosition[0] || mouse[1] != lastMousePosition[1])) {
                hoverStartTime = -1;
            }

            lastMousePosition = mouse;
            trackDelay = true;
            return false;
        }

        return true;
    }

    public static TooltipContext createTooltipContext(TooltipRequest request, TooltipContext previousContext) {
        final TooltipContext context = previousContext != null ? new TooltipContext(request, previousContext)
            : new TooltipContext(request, themeManager.getRendererFor(request));

        if (Config.keyboardModifiers.isEnabled()) {
            updateSupportedModifiers(context);
        }

        enrichTooltip(context);
        return context;
    }

    private static void enrichTooltip(TooltipContext context) {
        final TooltipModifier activeModifier = activeModifier();
        final TooltipRenderer renderer = context.getRenderer();
        final TooltipStyle style = renderer.getStyle();
        final List<SectionComponent> headerSections = new ArrayList<>();
        final List<SectionComponent> bodySections = new ArrayList<>();
        final List<SectionComponent> footerSections = new ArrayList<>();
        final Comparator<SectionComponent> byOrder = Comparator
            .comparingInt(s -> style.getAsInt("sections." + s.getSectionId() + ".order", 0));

        context.setActiveModifier(activeModifier);

        for (TooltipRegistry.Enricher enricher : TooltipRegistry.getEnrichers()) {
            final EnumSet<TooltipModifier> modes = renderer.getEnricherModes(enricher.sectionId(), enricher.mode());
            final EnricherPlace place = renderer.getEnricherPlace(enricher.sectionId(), enricher.place());

            if (modes.contains(TooltipModifier.NONE) && (place == EnricherPlace.HEADER || place == EnricherPlace.FOOTER)
                || modes.contains(activeModifier)) {
                final SectionComponent section = buildSection(enricher, context);

                if (section != null) {
                    if (place == EnricherPlace.HEADER) {
                        headerSections.add(section);
                    } else if (place == EnricherPlace.BODY) {
                        bodySections.add(section);
                    } else if (place == EnricherPlace.FOOTER) {
                        footerSections.add(section);
                    }
                }
            }
        }

        if (bodySections.isEmpty() && activeModifier != TooltipModifier.NONE) {
            bodySections.addAll(fallbackBuildBodyList(context));
        }

        headerSections.sort(byOrder);
        bodySections.sort(byOrder);
        footerSections.sort(byOrder);

        context.addSection("header", new ArrayList<>(headerSections));
        context.addSection("body", new ArrayList<>(bodySections));
        context.addSection("footer", new ArrayList<>(footerSections));

        for (var listener : TooltipRegistry.contextListeners) {
            listener.accept(context);
        }
    }

    private static void updateSupportedModifiers(TooltipContext context) {
        final TooltipRenderer renderer = context.getRenderer();

        for (TooltipRegistry.Enricher enricher : TooltipRegistry.getEnrichers()) {
            final EnricherPlace place = renderer.getEnricherPlace(enricher.sectionId(), enricher.place());

            if ("itemInfo".equals(enricher.sectionId()) || place != EnricherPlace.BODY) {
                continue;
            }

            final EnumSet<TooltipModifier> modes = renderer.getEnricherModes(enricher.sectionId(), enricher.mode());
            TooltipLines noneComponents = null;

            if (modes.contains(TooltipModifier.NONE)) {
                context.setActiveModifier(TooltipModifier.NONE);
                noneComponents = build(enricher, context);
            }

            for (TooltipModifier modifier : modes) {
                if (modifier == TooltipModifier.NONE || context.getSupportedModifiers().contains(modifier)) {
                    continue;
                }

                context.setActiveModifier(modifier);
                final TooltipLines result = build(enricher, context);

                if (result != null && !result.isEmpty()
                    && (noneComponents == null || !result.equals(noneComponents))) {
                    context.supportModifiers(modifier);
                }
            }
        }
    }

    private static List<SectionComponent> fallbackBuildBodyList(TooltipContext context) {
        final List<SectionComponent> bodySections = new ArrayList<>();
        final TooltipRenderer renderer = context.getRenderer();
        context.setActiveModifier(TooltipModifier.NONE);

        for (TooltipRegistry.Enricher enricher : TooltipRegistry.getEnrichers()) {
            final EnumSet<TooltipModifier> modes = renderer.getEnricherModes(enricher.sectionId(), enricher.mode());
            final EnricherPlace place = renderer.getEnricherPlace(enricher.sectionId(), enricher.place());

            if (place == EnricherPlace.BODY && modes.contains(TooltipModifier.NONE)) {
                final SectionComponent section = buildSection(enricher, context);
                if (section != null) {
                    bodySections.add(section);
                }
            }
        }

        return bodySections;
    }

    private static SectionComponent buildSection(TooltipRegistry.Enricher enricher, TooltipContext context) {
        final TooltipLines result = build(enricher, context);

        if (result == null || result.isEmpty()) {
            return null;
        }

        final String sectionId = enricher.sectionId();
        return new SectionComponent(
            sectionId,
            context.getRenderer().getSectionBox("sections." + sectionId),
            result.build(context));
    }

    private static TooltipLines build(TooltipRegistry.Enricher enricher, TooltipContext context) {
        try {
            return enricher.build(context);
        } catch (Exception | LinkageError e) {
            report("Error building tooltip enricher '" + enricher.sectionId() + "': " + e);
            return null;
        }
    }

    public static TooltipContext getLastTooltipContext() {
        return tooltipCache.context;
    }

    public static void drawLastTooltip() {
        if (tooltipCache.context == null) {
            if (trackDelay) {
                trackDelay = false;
            } else {
                hoverStartTime = -1;
            }
        } else if (renderLastTooltip) {
            try {
                tooltipCache.context.drawAtMousePosition(lastMousePosition[0], lastMousePosition[1]);
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                recover("draw", e);
                failedRequest = tooltipCache.request;
                tooltipCache.reset();
            }
            renderLastTooltip = false;
        } else {
            tooltipCache.reset();
            hoverStartTime = -1;
            trackDelay = false;
        }
    }

    public static boolean nextTooltipPage() {
        try {
            return tooltipCache.context != null && tooltipCache.context.nextTooltipPage();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            recover("page", e);
            return false;
        }
    }

    public static boolean previousTooltipPage() {
        try {
            return tooltipCache.context != null && tooltipCache.context.previousTooltipPage();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            recover("page", e);
            return false;
        }
    }

    public static TooltipModifier activeModifier() {
        if (Env.screen.shiftDown()) {
            return TooltipModifier.SHIFT;
        } else if (Env.screen.ctrlDown()) {
            return TooltipModifier.CTRL;
        } else if (Env.screen.altDown()) {
            return TooltipModifier.ALT;
        }
        return TooltipModifier.NONE;
    }

    private static int metaHash() {
        return (Env.screen.altDown() ? 1 << 27 : 0) | (Env.screen.shiftDown() ? 1 << 26 : 0)
            | (Env.screen.ctrlDown() ? 1 << 25 : 0);
    }
}
