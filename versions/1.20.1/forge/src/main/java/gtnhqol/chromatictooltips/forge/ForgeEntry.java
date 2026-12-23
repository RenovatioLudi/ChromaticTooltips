package gtnhqol.chromatictooltips.forge;

import java.nio.file.Path;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.chromatictooltips.ChromaticTooltips;
import gtnhqol.chromatictooltips.client.Gathered;
import gtnhqol.chromatictooltips.client.Tooltips;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.client.settings.KeyModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

/** The Forge 1.20.1 entry point. Client-only: on a dedicated server it does nothing. */
@Mod(ChromaticTooltips.MODID)
public final class ForgeEntry {

    public ForgeEntry() {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        Client.init(FMLJavaModLoadingContext.get().getModEventBus());
    }

    /** Kept in its own class so a server never loads the client classes it names. */
    private static final class Client implements ChromaticTooltips.Platform {
        static void init(IEventBus modBus) {
            KeyMapping next = new KeyMapping(ChromaticTooltips.KEY_NEXT_PAGE, KeyConflictContext.GUI,
                    InputConstants.Type.KEYSYM, InputConstants.KEY_Z, ChromaticTooltips.CATEGORY);
            KeyMapping previous = new KeyMapping(ChromaticTooltips.KEY_PREVIOUS_PAGE, KeyConflictContext.GUI,
                    InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), ChromaticTooltips.CATEGORY);

            ChromaticTooltips.init(new Client(), next, previous);

            modBus.addListener((RegisterKeyMappingsEvent e) -> {
                e.register(next);
                e.register(previous);
            });
            modBus.addListener((RegisterClientReloadListenersEvent e) ->
                    e.registerReloadListener((ResourceManagerReloadListener) manager -> ChromaticTooltips.onReload()));

            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
                if (e.phase == TickEvent.Phase.END) ChromaticTooltips.onClientTick();
            });
            // Before the loader wraps them to the screen.
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, RenderTooltipEvent.GatherComponents.class,
                    e -> Gathered.remember(e.getTooltipElements()));
            // Last, so that the lines other mods add are all there.
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, RenderTooltipEvent.Pre.class, e -> {
                if (Tooltips.intercept(e.getComponents(), e.getItemStack(), false)) e.setCanceled(true);
            });
            // Last, so that other mods' overlays are under the tooltip.
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ScreenEvent.Render.Post.class, e -> {
                if (e.getScreen() == Tooltips.screen()) ChromaticTooltips.drawTooltips(e.getGuiGraphics());
            });
        }

        @Override
        public Path configDir() {
            return FMLPaths.CONFIGDIR.get();
        }

        @Override
        public boolean isModPack(PackResources pack) {
            String id = pack.packId();
            return id.equals("mod_resources") || id.startsWith("mod:")
                    || pack.getClass().getName().startsWith("net.minecraftforge");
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
}
