package gtnhqol.chromatictooltips.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Loads the theme files from the resource packs and picks the style for a request (util/ThemeManager). */
public class ThemeManager {

    private static final String DEFAULT_FILE = "tooltip.json";

    /** One resource pack's view of assets/chromatictooltips/. */
    public interface Pack {

        /** Assets shipped inside a mod's jar (this mod's or an add-on's), not a resource pack the player chose. */
        boolean builtin();

        boolean has(String file);

        String read(String file) throws Exception;
    }

    /** Lowest priority first. */
    private java.util.function.Supplier<List<Pack>> packSource = Collections::emptyList;
    private List<Pack> packs = Collections.emptyList();

    private TooltipRenderer defaultTooltipRenderer = null;
    private final Map<String, List<TooltipRenderer>> otherTooltipRenderers = new HashMap<>();

    public void setPackSource(java.util.function.Supplier<List<Pack>> packSource) {
        this.packSource = packSource;
    }

    public void reloadThemes() {
        this.defaultTooltipRenderer = null;
        this.otherTooltipRenderers.clear();
        this.packs = this.packSource.get();

        loadTooltipResource(null);
        loadTooltipResource("default");

        if (this.defaultTooltipRenderer == null) {
            this.defaultTooltipRenderer = new TooltipRenderer(new TooltipStyle());
        }
    }

    public TooltipRenderer getRendererFor(TooltipRequest request) {
        if (this.defaultTooltipRenderer == null) {
            reloadThemes();
        }

        final String fallbackContext = request.target.isItem() ? "item"
            : (request.target.isFluid() ? "fluid" : "default");
        final String context = request.context != null ? request.context : fallbackContext;

        if ("default".equals(context)) {
            return this.defaultTooltipRenderer;
        }

        TooltipRenderer renderer = findRenderer(context, request.target);

        if (renderer == null && (request.target.isItem() || request.target.isFluid())
            && !fallbackContext.equals(context)) {
            renderer = findRenderer(fallbackContext, request.target);
        }

        if (renderer == null && request.target.isFluid()) {
            renderer = findRenderer("item", null);
        }

        return renderer != null ? renderer : this.defaultTooltipRenderer;
    }

    private TooltipRenderer findRenderer(String context, TooltipTarget target) {
        if (!"default".equals(context) && !this.otherTooltipRenderers.containsKey(context)) {
            this.otherTooltipRenderers.put(context, new ArrayList<>());
            loadTooltipResource(context);
        }

        for (TooltipRenderer renderer : this.otherTooltipRenderers.getOrDefault(context, Collections.emptyList())) {
            // a fluid falling back to the item styles passes no target: only an unfiltered style can match
            try {
                if (renderer.matches(target)) {
                    return renderer;
                }
            } catch (NullPointerException e) {
                // the original's filters swallow this too
            }
        }

        return null;
    }

    private void parseStyle(String json, String context) {
        for (TooltipStyle style : new Parser().parse(json)) {
            String localContext = context != null ? context : style.getAsString("context", null);

            if (localContext == null && style.containsKey("filter")) {
                localContext = "item";
            }

            if (localContext == null || "default".equals(localContext)) {
                this.defaultTooltipRenderer = new TooltipRenderer(style);
            } else {
                this.otherTooltipRenderers.computeIfAbsent(localContext, k -> new ArrayList<>())
                    .add(new TooltipRenderer(style));
            }
        }
    }

    private String getResource(String file) {
        try {
            for (int i = this.packs.size() - 1; i >= 0; --i) {
                final Pack pack = this.packs.get(i);

                if (Config.enabledResourcePackThemes || pack.builtin()) {
                    if (pack.has(file)) {
                        return pack.read(file);
                    }
                    if (!DEFAULT_FILE.equals(file) && pack.has(DEFAULT_FILE)) {
                        return null;
                    }
                }
            }
        } catch (Exception e) {
            Env.warn.accept("Failed to read " + file + ": " + e);
        }
        return null;
    }

    private void loadTooltipResource(String context) {
        final String file = context != null ? "tooltip." + context + ".json" : DEFAULT_FILE;
        final String json = getResource(file);

        if (json != null) {
            try {
                parseStyle(json, context);
            } catch (Exception | StackOverflowError e) {
                Env.warn.accept("Failed to load '" + file + "': " + e);
            }
        }
    }
}
