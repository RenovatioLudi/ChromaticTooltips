package gtnhqol.chromatictooltips.jei;

import gtnhqol.chromatictooltips.ChromaticTooltips;
import gtnhqol.chromatictooltips.client.FluidTarget;
import gtnhqol.chromatictooltips.client.Tooltips;
import java.util.Optional;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientTypeWithSubtypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
//#if >=26.1.2
import net.minecraft.resources.Identifier;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/**
 * Tells the tooltips what the recipe viewer shows under the mouse. JEI finds this class itself; nothing else in the
 * mod names it, so the mod runs without JEI (and without NEI Rewrite, which serves the same API).
 */
@JeiPlugin
public final class ChromaticJeiPlugin implements IModPlugin {

    //#if >=26.1.2
    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(ChromaticTooltips.MODID, "hover");
    }
    //#elif 1.21.1
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(ChromaticTooltips.MODID, "hover");
    }
    //#else
    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(ChromaticTooltips.MODID, "hover");
    }
    //#endif

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        Tooltips.viewerItem = () -> hovered(runtime);
        Tooltips.viewerFluid = () -> hoveredFluid(runtime);
    }

    @Override
    public void onRuntimeUnavailable() {
        Tooltips.viewerItem = () -> ItemStack.EMPTY;
        Tooltips.viewerFluid = () -> null;
    }

    private static FluidTarget hoveredFluid(IJeiRuntime runtime) {
        return hoveredFluid(runtime, runtime.getJeiHelpers().getPlatformFluidHelper().getFluidIngredientType());
    }

    private static <T> FluidTarget hoveredFluid(IJeiRuntime runtime, IIngredientTypeWithSubtypes<Fluid, T> type) {
        Optional<ITypedIngredient<?>> over = runtime.getIngredientListOverlay().getIngredientUnderMouse();
        if (over.isEmpty()) over = runtime.getBookmarkOverlay().getIngredientUnderMouse();

        final boolean listed = over.isPresent();
        T found = listed ? over.get().getIngredient(type).orElse(null)
                : runtime.getRecipesGui().getIngredientUnderMouse(type).orElse(null);
        if (found == null) return null;

        final var helper = runtime.getIngredientManager().getIngredientHelper(type);
        // JEI counts in droplets on Fabric and in millibuckets elsewhere.
        final long bucket = runtime.getJeiHelpers().getPlatformFluidHelper().bucketVolume();
        final long amount = listed ? 0 : Math.max(0, helper.getAmount(found)) * 1000 / bucket;
        return new FluidTarget(type.getBase(found), helper.getDisplayName(found), amount);
    }

    private static ItemStack hovered(IJeiRuntime runtime) {
        Optional<ITypedIngredient<?>> over = runtime.getIngredientListOverlay().getIngredientUnderMouse();
        if (over.isEmpty()) over = runtime.getBookmarkOverlay().getIngredientUnderMouse();
        if (over.isPresent()) {
            ItemStack stack = over.flatMap(ITypedIngredient::getItemStack).orElse(ItemStack.EMPTY);
            if (!stack.isEmpty()) return stack;
        }
        ItemStack recipe = runtime.getRecipesGui().getIngredientUnderMouse(VanillaTypes.ITEM_STACK).orElse(ItemStack.EMPTY);
        if (!recipe.isEmpty()) return recipe;
        Minecraft mc = Minecraft.getInstance();
        //#if <=26.1.2
        Screen screen = mc.screen;
        //#else
        Screen screen = mc.gui.screen();
        //#endif
        if (screen == null) return ItemStack.EMPTY;
        var w = mc.getWindow();
        //#if 26.4
        double mx = mc.mouseHandler.getScaledXPos(w);
        double my = mc.mouseHandler.getScaledYPos(w);
        //#else
        double mx = mc.mouseHandler.xpos() * w.getGuiScaledWidth() / w.getScreenWidth();
        double my = mc.mouseHandler.ypos() * w.getGuiScaledHeight() / w.getScreenHeight();
        //#endif
        return runtime.getScreenHelper().getClickableIngredientUnderMouse(screen, mx, my)
                .map(c -> c.getTypedIngredient().getItemStack())
                .flatMap(Optional::stream)
                .findFirst()
                .orElse(ItemStack.EMPTY);
    }
}
