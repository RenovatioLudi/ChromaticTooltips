package gtnhqol.chromatictooltips.fabric;

import java.nio.file.Path;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.chromatictooltips.ChromaticTooltips;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.Event;
//#if <=1.21.1
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
//#else
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.resources.Identifier;
//#endif
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/** The Fabric entry point (fabric.mod.json, "client"). */
public final class FabricClient implements ClientModInitializer, ChromaticTooltips.Platform {

    @Override
    public void onInitializeClient() {
        //#if <=1.21.1
        KeyMapping next = KeyBindingHelper.registerKeyBinding(new KeyMapping(ChromaticTooltips.KEY_NEXT_PAGE,
                InputConstants.Type.KEYSYM, InputConstants.KEY_Z, ChromaticTooltips.CATEGORY));
        KeyMapping previous = KeyBindingHelper.registerKeyBinding(new KeyMapping(ChromaticTooltips.KEY_PREVIOUS_PAGE,
                InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), ChromaticTooltips.CATEGORY));
        //#elif <=26.2
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ChromaticTooltips.MODID, "main"));
        KeyMapping next = KeyMappingHelper.registerKeyMapping(new KeyMapping(ChromaticTooltips.KEY_NEXT_PAGE,
                InputConstants.Type.KEYSYM, InputConstants.KEY_Z, category));
        KeyMapping previous = KeyMappingHelper.registerKeyMapping(new KeyMapping(ChromaticTooltips.KEY_PREVIOUS_PAGE,
                InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), category));
        //#else
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ChromaticTooltips.MODID, "main"));
        KeyMapping next = KeyMappingHelper.registerKeyMapping(new KeyMapping(ChromaticTooltips.KEY_NEXT_PAGE,
                InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, category));
        KeyMapping previous = KeyMappingHelper.registerKeyMapping(new KeyMapping(ChromaticTooltips.KEY_PREVIOUS_PAGE,
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        //#endif

        ChromaticTooltips.init(this, next, previous);
        registerReload();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> ChromaticTooltips.onClientTick());

        // A phase after the default one, so that other mods' overlays are under the tooltip.
        //#if <=1.20.1
        ResourceLocation late = new ResourceLocation(ChromaticTooltips.MODID, "late");
        //#elif <=1.21.1
        ResourceLocation late = ResourceLocation.fromNamespaceAndPath(ChromaticTooltips.MODID, "late");
        //#else
        Identifier late = Identifier.fromNamespaceAndPath(ChromaticTooltips.MODID, "late");
        //#endif
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            //#if <=1.21.1
            var after = ScreenEvents.afterRender(screen);
            //#else
            var after = ScreenEvents.afterExtract(screen);
            //#endif
            after.addPhaseOrdering(Event.DEFAULT_PHASE, late);
            //#if >=26.4
            after.register(late, (shown, graphics) -> ChromaticTooltips.drawTooltips(graphics));
            //#else
            after.register(late, (shown, graphics, mouseX, mouseY, delta) -> ChromaticTooltips.drawTooltips(graphics));
            //#endif
        });
    }

    private void registerReload() {
        //#if <=1.21.1
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new ReloadListener());
        //#else
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                Identifier.fromNamespaceAndPath(ChromaticTooltips.MODID, "styles"),
                (ResourceManagerReloadListener) manager -> ChromaticTooltips.onReload());
        //#endif
    }

    //#if <=1.21.1
    private static final class ReloadListener
            implements ResourceManagerReloadListener, IdentifiableResourceReloadListener {

        @Override
        public ResourceLocation getFabricId() {
            return ResourceLocation.tryParse(ChromaticTooltips.MODID + ":styles");
        }

        @Override
        public void onResourceManagerReload(ResourceManager manager) {
            ChromaticTooltips.onReload();
        }
    }

    //#endif
    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean isModPack(PackResources pack) {
        return pack.getClass().getName().startsWith("net.fabricmc.fabric") || "fabric".equals(pack.packId());
    }

    @Override
    public InputConstants.Key boundKey(KeyMapping key) {
        //#if <=1.21.1
        return KeyBindingHelper.getBoundKeyOf(key);
        //#else
        return KeyMappingHelper.getBoundKeyOf(key);
        //#endif
    }
}
