package gtnhqol.chromatictooltips.client;

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.Minecraft;
//#if <=1.21.1
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.resources.Identifier;
//#endif

/** Texture paths from style files, and their sizes. */
public final class Textures {

    private static final Map<String, int[]> SIZES = new HashMap<>();

    private Textures() {}

    public static void clear() {
        SIZES.clear();
    }

    //#if <=1.21.1
    public static ResourceLocation id(String path) {
        ResourceLocation id = ResourceLocation.tryParse(path);
        // 1.7.10 allowed capitals in paths; the game no longer does.
        if (id == null) id = ResourceLocation.tryParse(path.toLowerCase(Locale.ROOT));
        return id != null ? id : ResourceLocation.tryParse("chromatictooltips:textures/missing.png");
    }
    //#else
    public static Identifier id(String path) {
        Identifier id = Identifier.tryParse(path);
        // 1.7.10 allowed capitals in paths; the game no longer does.
        if (id == null) id = Identifier.tryParse(path.toLowerCase(Locale.ROOT));
        return id != null ? id : Identifier.tryParse("chromatictooltips:textures/missing.png");
    }
    //#endif

    /** {width, height} from the PNG header, or null. */
    public static int[] size(String path) {
        if (SIZES.containsKey(path)) return SIZES.get(path);

        int[] size = null;
        final var resource = Minecraft.getInstance().getResourceManager().getResource(id(path));

        if (resource.isPresent()) {
            try (InputStream stream = resource.get().open()) {
                final DataInputStream data = new DataInputStream(stream);
                data.readFully(new byte[16]);
                final int width = data.readInt();
                final int height = data.readInt();
                if (width > 0 && height > 0) size = new int[] { width, height };
            } catch (Exception ignored) {}
        }

        SIZES.put(path, size);
        return size;
    }
}
