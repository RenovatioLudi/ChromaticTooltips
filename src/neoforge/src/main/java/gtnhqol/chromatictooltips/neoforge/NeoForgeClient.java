package gtnhqol.chromatictooltips.neoforge;

import java.nio.file.Path;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.chromatictooltips.ChromaticTooltips;
import gtnhqol.chromatictooltips.client.Gathered;
import gtnhqol.chromatictooltips.client.Tooltips;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
//#if 26.1.2 26.2
import net.minecraft.client.Minecraft;
//#elif 1.21.1
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidUtil;
//#endif
//#if >=26.1.2
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
//#endif
//#if >=26.1.2
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
//#else
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
//#endif
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;

/** The NeoForge entry point: a client-only mod (it does nothing on a dedicated server). */
@Mod(value = ChromaticTooltips.MODID, dist = Dist.CLIENT)
public final class NeoForgeClient implements ChromaticTooltips.Platform {

    //#if <=1.21.1
    private static final String CATEGORY = ChromaticTooltips.CATEGORY;
    //#else
    private static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(ChromaticTooltips.MODID, "main"));
    //#endif

    public NeoForgeClient(IEventBus modBus) {
        //#if <=26.2
        InputConstants.Type type = InputConstants.Type.KEYSYM;
        //#else
        InputConstants.Type type = InputConstants.Type.KEYBOARD;
        //#endif
        KeyMapping next = new KeyMapping(ChromaticTooltips.KEY_NEXT_PAGE, KeyConflictContext.GUI, type,
                InputConstants.KEY_Z, CATEGORY);
        KeyMapping previous = new KeyMapping(ChromaticTooltips.KEY_PREVIOUS_PAGE, KeyConflictContext.GUI, type,
                InputConstants.UNKNOWN.getValue(), CATEGORY);

        ChromaticTooltips.init(this, next, previous);

        //#if <=1.21.1
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(next);
            e.register(previous);
        });
        modBus.addListener((RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener((ResourceManagerReloadListener) manager -> ChromaticTooltips.onReload()));
        //#else
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.registerCategory(CATEGORY);
            e.register(next);
            e.register(previous);
        });
        modBus.addListener((AddClientReloadListenersEvent e) -> e.addListener(
                Identifier.fromNamespaceAndPath(ChromaticTooltips.MODID, "styles"),
                (ResourceManagerReloadListener) manager -> ChromaticTooltips.onReload()));
        //#endif

        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> ChromaticTooltips.onClientTick());
        // Before the loader wraps them to the screen.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, RenderTooltipEvent.GatherComponents.class,
                e -> Gathered.remember(e.getTooltipElements()));
        // Last, so that the lines other mods add are all there.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, RenderTooltipEvent.Pre.class, e -> {
            if (!Tooltips.laidOutElsewhere()
                    && Tooltips.intercept(e.getComponents(), e.getItemStack(), false)) {
                e.setCanceled(true);
            }
        });
        // Last, so that other mods' overlays are under the tooltip. With layered screens only the top one draws.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ScreenEvent.Render.Post.class, e -> {
            if (e.getScreen() == Tooltips.screen()) ChromaticTooltips.drawTooltips(e.getGuiGraphics());
        });
    }

    @Override
    public String modName(String namespace) {
        return ModList.get()
                .getModContainerById(namespace)
                .map(mod -> mod.getModInfo().getDisplayName())
                .orElse("Minecraft");
    }

    @Override
    public Slot hoveredSlot(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> container)) return null;

        //#if <=1.21.1
        return container.getSlotUnderMouse();
        //#elif <=26.3
        return container.getHoveredSlot();
        //#else
        return container.getRawHoveredSlot();
        //#endif
    }

    @Override
    public ChromaticTooltips.ContainedFluid fluidIn(ItemStack stack) {
        ItemStack single = stack.copy();
        single.setCount(1);
        //#if <=1.21.1
        var fluid = FluidUtil.getFluidContained(single).orElse(null);
        if (fluid == null || fluid.isEmpty()) return null;
        //#else
        var fluid = FluidUtil.getFirstStackContained(single);
        if (fluid.isEmpty()) return null;
        //#endif
        return new ChromaticTooltips.ContainedFluid(fluid.getFluid(), fluid.getAmount());
    }

    //#if >=26.1.2
    @Override
    public int modelTint(net.minecraft.world.level.material.Fluid fluid, net.minecraft.client.color.block.BlockTintSource source) {
        // A fluid with no block in the world is only known by its stack. NeoForge changed the
        // parameter type of colorAsStack between 26.4 builds, so it is looked up by name.
        if (source instanceof net.neoforged.neoforge.client.fluid.FluidTintSource tint) {
            for (var method : net.neoforged.neoforge.client.fluid.FluidTintSource.class.getMethods()) {
                if (!method.getName().equals("colorAsStack") || method.getParameterCount() != 1) continue;
                try {
                    return (int) method.invoke(tint, new net.neoforged.neoforge.fluids.FluidStack(fluid, 1000));
                } catch (ReflectiveOperationException e) {
                    break;
                }
            }
        }
        return source.color(fluid.defaultFluidState().createLegacyBlock());
    }

    //#endif
    //#if <=1.21.1
    @Override
    public String fluidTexture(Fluid fluid) {
        var texture = IClientFluidTypeExtensions.of(fluid).getStillTexture(
                new net.neoforged.neoforge.fluids.FluidStack(fluid, 1000));
        return texture == null ? null : texture.toString();
    }

    @Override
    public int fluidTint(Fluid fluid) {
        return IClientFluidTypeExtensions.of(fluid)
                .getTintColor(new net.neoforged.neoforge.fluids.FluidStack(fluid, 1000)) & 0xFFFFFF;
    }

    @Override
    public int burnTime(ItemStack stack) {
        return stack.getBurnTime(null);
    }

    @Override
    public int itemTint(ItemStack stack, int tintIndex) {
        return Minecraft.getInstance().getItemColors().getColor(stack, tintIndex);
    }

    //#elif <=26.2
    @Override
    public int burnTime(ItemStack stack) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : stack.getBurnTime(null, level.fuelValues());
    }

    //#endif
    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean isModPack(PackResources pack) {
        String id = pack.packId();
        return id.equals("mod_resources") || id.startsWith("mod/") || id.startsWith("mod:")
                || pack.getClass().getName().startsWith("net.neoforged");
    }

    @Override
    public boolean modifierHeld(KeyMapping key) {
        KeyModifier modifier = key.getKeyModifier();
        return modifier == KeyModifier.NONE || modifier.isActive(KeyConflictContext.GUI);
    }

    @Override
    public boolean hasModifier(KeyMapping key) {
        return key.getKeyModifier() != KeyModifier.NONE;
    }

    @Override
    public InputConstants.Key boundKey(KeyMapping key) {
        return key.getKey();
    }
}
