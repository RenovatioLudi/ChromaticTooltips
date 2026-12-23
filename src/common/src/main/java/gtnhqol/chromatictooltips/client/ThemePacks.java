package gtnhqol.chromatictooltips.client;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Predicate;

import gtnhqol.chromatictooltips.ChromaticTooltips;
import gtnhqol.chromatictooltips.core.ThemeManager;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;

/** The loaded packs' chromatictooltips folders, lowest priority first. */
public final class ThemePacks {

    private ThemePacks() {}

    public static List<ThemeManager.Pack> list(Predicate<PackResources> isModPack) {
        return Minecraft.getInstance().getResourceManager().listPacks()
            .<ThemeManager.Pack>map(pack -> new ThemeManager.Pack() {

                @Override
                public boolean builtin() {
                    return isModPack.test(pack);
                }

                @Override
                public boolean has(String file) {
                    return pack.getResource(PackType.CLIENT_RESOURCES, Textures.id(ChromaticTooltips.MODID + ":" + file))
                        != null;
                }

                @Override
                public String read(String file) throws Exception {
                    try (InputStream stream = pack
                        .getResource(PackType.CLIENT_RESOURCES, Textures.id(ChromaticTooltips.MODID + ":" + file))
                        .get()) {
                        return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                    }
                }
            }).toList();
    }
}
