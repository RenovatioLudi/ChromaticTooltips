package gtnhqol.chromatictooltips;

import java.nio.file.Path;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;

import gtnhqol.chromatictooltips.client.ItemPalette;
import gtnhqol.chromatictooltips.client.McCanvas;
import gtnhqol.chromatictooltips.client.McFont;
import gtnhqol.chromatictooltips.client.McScreen;
import gtnhqol.chromatictooltips.client.NeiHotkeys;
import gtnhqol.chromatictooltips.client.Textures;
import gtnhqol.chromatictooltips.client.ThemePacks;
import gtnhqol.chromatictooltips.client.Tooltips;
import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.ConfigFile;
import gtnhqol.chromatictooltips.core.Env;
import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipHandler;
import gtnhqol.chromatictooltips.core.TooltipRegistry;
import gtnhqol.chromatictooltips.core.enricher.ContextInfoEnricher;
import gtnhqol.chromatictooltips.core.enricher.EnchantmentEnricher;
import gtnhqol.chromatictooltips.core.enricher.FluidInfoEnricher;
import gtnhqol.chromatictooltips.core.enricher.HotkeyEnricher;
import gtnhqol.chromatictooltips.core.enricher.ItemStatsEnricher;
import gtnhqol.chromatictooltips.core.enricher.KeyboardModifierEnricher;
import gtnhqol.chromatictooltips.core.enricher.ModInfoEnricher;
import gtnhqol.chromatictooltips.core.enricher.OreDictionaryEnricher;
import gtnhqol.chromatictooltips.core.enricher.StackSizeEnricher;
import gtnhqol.chromatictooltips.core.enricher.ItemInfoEnricher;
import gtnhqol.chromatictooltips.core.enricher.TitleEnricher;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.Minecraft;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.server.packs.PackResources;
import org.slf4j.Logger;

/**
 * The shared part of the mod. The loader modules (fabric/, neoforge/, and forge/ for 1.20.1) create the page keys,
 * hand over tooltips to {@code client.Tooltips} and call the hooks below.
 */
public final class ChromaticTooltips {

    public static final String MODID = "chromatictooltips";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final String KEY_NEXT_PAGE = "key." + MODID + ".next_page";
    public static final String KEY_PREVIOUS_PAGE = "key." + MODID + ".previous_page";
    //#if <=1.21.1
    /** The controls screen section: a translation key before 26.1, a KeyMapping.Category made by the loader after. */
    public static final String CATEGORY = "key.categories." + MODID;
    //#endif

    /** What only the loader knows. */
    public interface Platform {

        Path configDir();

        /** A pack made of what mods ship, not one the player added. */
        boolean isModPack(PackResources pack);

        InputConstants.Key boundKey(KeyMapping key);

        /** Whether the Ctrl, Shift or Alt that Forge and NeoForge can add to a key binding is held. */
        default boolean modifierHeld(KeyMapping key) {
            return true;
        }

        default boolean hasModifier(KeyMapping key) {
            return false;
        }

        String modName(String namespace);

        /** The slot under the mouse, or null. */
        Slot hoveredSlot(Screen screen);

        /** The fluid one of these items holds, or null. */
        default ContainedFluid fluidIn(ItemStack stack) {
            return null;
        }

        //#if <=1.21.1
        /** The still texture of the fluid as "modid:block/name", or null to guess it from the fluid's id. */
        default String fluidTexture(Fluid fluid) {
            return null;
        }

        //#endif
        //#if 1.20.1
        /** What eating this stack restores, or null. Forge lets it differ from stack to stack. */
        default net.minecraft.world.food.FoodProperties food(ItemStack stack) {
            return stack.getItem().getFoodProperties();
        }

        //#endif
        //#if >=26.1.2
        /** The color the fluid's model is tinted with, or -1 for none. */
        default int modelTint(Fluid fluid, net.minecraft.client.color.block.BlockTintSource source) {
            return source.color(fluid.defaultFluidState().createLegacyBlock());
        }

        //#endif
        /** The color a fluid's gray texture is multiplied by. */
        default int fluidTint(Fluid fluid) {
            // The game colors water by biome; this is its usual blue.
            final String id = BuiltInRegistries.FLUID.getKey(fluid).toString();
            return "minecraft:water".equals(id) || "minecraft:flowing_water".equals(id) ? 0x3F76E4 : 0xFFFFFF;
        }
        //#if <=26.2

        /** Ticks the item burns in a furnace. */
        int burnTime(ItemStack stack);
        //#endif
        //#if <=1.21.1

        /** The color layer tintIndex of the item's model is multiplied by. */
        int itemTint(ItemStack stack, int tintIndex);
        //#endif
    }

    /** @param amount in millibuckets */
    public record ContainedFluid(Fluid fluid, long amount) {}

    private static Platform platform;
    private static KeyMapping nextPage;
    private static KeyMapping previousPage;
    private static boolean nextPageDown = false;
    private static boolean previousPageDown = false;

    private ChromaticTooltips() {
    }

    /** Called once by the loader's client entry point, before the first resource load. */
    public static void init(Platform loader, KeyMapping next, KeyMapping previous) {
        platform = loader;
        nextPage = next;
        previousPage = previous;

        Env.font = new McFont();
        Env.canvas = McCanvas.INSTANCE;
        Env.screen = new McScreen();
        Env.lang = (key, args) -> I18n.get(key, args);
        Env.hasLang = key -> Language.getInstance().has(key);
        Env.textureSize = Textures::size;
        Env.warn = LOGGER::warn;
        Env.nextPageKey = () -> keyName(nextPage);
        Env.previousPageKey = () -> keyName(previousPage);
        Config.advancedItemTooltips = () -> Minecraft.getInstance().options.advancedItemTooltips;

        TooltipHandler.getThemeManager().setPackSource(() -> ThemePacks.list(platform::isModPack));

        // The original's order, which is also the order of the sections.
        TooltipRegistry.addEnricher(new TitleEnricher());
        TooltipRegistry.addEnricher(new KeyboardModifierEnricher());
        TooltipRegistry.addEnricher(new ItemStatsEnricher(true));
        TooltipRegistry.addEnricher(new StackSizeEnricher());
        TooltipRegistry.addEnricher(new HotkeyEnricher());
        TooltipRegistry.addEnricher(new ItemInfoEnricher());
        TooltipRegistry.addEnricher(new FluidInfoEnricher());
        TooltipRegistry.addEnricher(new EnchantmentEnricher());
        TooltipRegistry.addEnricher(new ItemStatsEnricher(false));
        TooltipRegistry.addEnricher(new OreDictionaryEnricher());
        TooltipRegistry.addEnricher(new ContextInfoEnricher());
        TooltipRegistry.addEnricher(new ModInfoEnricher());

        TooltipRegistry.hotkeyListeners.add(NeiHotkeys::fill);
    }

    public static Platform platform() {
        return platform;
    }

    private static String keyName(KeyMapping key) {
        return key.isUnbound() ? "" : key.getTranslatedKeyMessage().getString();
    }

    /** Called on every resource reload: the settings file and the style files are read again. */
    public static void onReload() {
        ConfigFile.load(platform.configDir().resolve(MODID + ".cfg"));
        TextUtil.reloadBlacklistPatterns();
        Textures.clear();
        ItemPalette.clear();
        TooltipHandler.reload();
    }

    /** Called after a screen and everything on it was drawn. */
    //#if <=1.21.1
    public static void drawTooltips(GuiGraphics graphics) {
    //#else
    public static void drawTooltips(GuiGraphicsExtractor graphics) {
    //#endif
        Tooltips.endFrame();
        McCanvas.INSTANCE.begin(graphics);
        try {
            TooltipHandler.drawLastTooltip();
        } finally {
            McCanvas.INSTANCE.end();
        }
    }

    /** Called at the end of every client tick. The page keys are read directly, so they work inside screens. */
    public static void onClientTick() {
        if (platform == null) return;

        final boolean next = isDown(nextPage);
        final boolean previous = isDown(previousPage);
        // With one key for both, Shift+Z must not also count as Z.
        final boolean shadowed = next && previous && platform.hasModifier(previousPage)
            && !platform.hasModifier(nextPage);

        if (next && !nextPageDown && !shadowed) {
            TooltipHandler.nextTooltipPage();
        } else if (previous && !previousPageDown) {
            TooltipHandler.previousTooltipPage();
        }

        nextPageDown = next;
        previousPageDown = previous;
    }

    private static boolean isDown(KeyMapping mapping) {
        if (mapping.isUnbound() || !platform.modifierHeld(mapping)) return false;
        final InputConstants.Key key = platform.boundKey(mapping);

        if (key.getType() != InputConstants.Type.MOUSE) {
            //#if <=26.2
            // A key GLFW cannot name is bound by scan code, which cannot be polled.
            if (key.getType() != InputConstants.Type.KEYSYM) return false;
            //#endif
            return McScreen.isKeyDown(key.getValue());
        }

        //#if <=1.21.1
        return org.lwjgl.glfw.GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(),
            key.getValue()) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        //#elif <=26.2
        return org.lwjgl.glfw.GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().handle(),
            key.getValue()) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        //#else
        final int pressed = org.lwjgl.sdl.SDLMouse.SDL_GetMouseState((java.nio.FloatBuffer) null,
            (java.nio.FloatBuffer) null);
        return (pressed & 1 << key.getValue() - 1) != 0;
        //#endif
    }
}
