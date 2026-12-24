package gtnhqol.chromatictooltips.client;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;

import javax.imageio.ImageIO;

import gtnhqol.chromatictooltips.ChromaticTooltips;
import gtnhqol.chromatictooltips.core.color.ItemColors;
import gtnhqol.chromatictooltips.core.color.PngPixels;
import gtnhqol.chromatictooltips.core.color.TooltipPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
//#if <=1.21.1
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
//#endif
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
//#if >=26.1.2
import java.lang.reflect.Field;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.world.item.ItemDisplayContext;
//#else
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
//#endif

/**
 * The colors of a tooltip, read from the textures the item or fluid is drawn with. 1.7.10 renders the icon off
 * screen; its own fallback reads the texture files, which is what this does.
 */
public final class ItemPalette {

    /** One texture of the icon and what the game multiplies it by. */
    private record Layer(String sprite, int tint) {}

    private static final int CACHE_SIZE = 2048;
    private static final Map<String, Supplier<TooltipPalette>> CACHE = new LinkedHashMap<>(64, 0.75f, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Supplier<TooltipPalette>> eldest) {
            return size() > CACHE_SIZE;
        }
    };

    private ItemPalette() {}

    public static void clear() {
        CACHE.clear();
    }

    /** Null when the icon cannot be read; the style then keeps its default colors. */
    static Supplier<TooltipPalette> item(ItemStack stack, IntUnaryOperator tint) {
        final Set<Layer> layers = new LinkedHashSet<>();
        final boolean flat = collect(stack, tint, layers);

        if (layers.isEmpty()) return null;

        return CACHE.computeIfAbsent(flat + " " + layers, key -> read(new ArrayList<>(layers), flat));
    }

    /** The still texture the game draws a fluid with, its sprite (null when there is none) and its tint. */
    record FluidLook(String texture, TextureAtlasSprite sprite, int tint) {}

    static FluidLook fluidLook(Fluid fluid) {
        //#if >=26.1.2
        final var model = Minecraft.getInstance()
            .getModelManager()
            .getFluidStateModelSet()
            .get(fluid.defaultFluidState());
        final var source = model.tintSource();
        final int color = source == null ? -1 : ChromaticTooltips.platform().modelTint(fluid, source);
        // Water answers "none" here, as its color depends on the biome.
        final int tint = color == -1 ? ChromaticTooltips.platform().fluidTint(fluid) : color & 0xFFFFFF;
        final TextureAtlasSprite sprite = model.stillMaterial().sprite();
        return new FluidLook(sprite.contents().name().toString(), sprite, tint);
        //#else
        final int tint = ChromaticTooltips.platform().fluidTint(fluid);
        final String texture = ChromaticTooltips.platform().fluidTexture(fluid);
        final TextureAtlasSprite sprite = texture == null ? null
            : Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.tryParse(texture));
        return new FluidLook(texture, sprite, tint);
        //#endif
    }

    /** The colors of the still texture the game draws the fluid with. */
    static Supplier<TooltipPalette> fluid(Fluid fluid) {
        final String id = BuiltInRegistries.FLUID.getKey(fluid).toString();
        final FluidLook look = fluidLook(fluid);
        final int tint = look.tint();
        final String texture = look.texture();

        return CACHE.computeIfAbsent("fluid " + id + " " + texture + " " + tint, key -> {
            final int colon = id.indexOf(':');
            final String guess = id.substring(0, colon) + ":block/" + id.substring(colon + 1);

            for (String sprite : new String[] { texture, guess + "_still", guess }) {
                final List<int[]> frames = sprite == null ? null : frames(sprite);
                if (frames != null) return ItemColors.fromFrames(frames, tint);
            }
            return ItemColors.fromColor(tint);
        });
    }

    //#if <=1.21.1
    private static boolean collect(ItemStack stack, IntUnaryOperator tint, Set<Layer> layers) {
        final BakedModel model = Minecraft.getInstance()
            .getItemRenderer()
            .getModel(stack, Minecraft.getInstance().level, null, 0);
        final RandomSource random = RandomSource.create(42L);

        if (!model.isCustomRenderer()) {
            // The sides of a block that the inventory shows; a flat item keeps all its quads unsorted.
            for (Direction side : new Direction[] { null, Direction.UP, Direction.NORTH, Direction.EAST }) {
                for (BakedQuad quad : model.getQuads(null, side, random)) {
                    layers.add(
                        new Layer(
                            quad.getSprite().contents().name().toString(),
                            quad.isTinted() ? tint.applyAsInt(quad.getTintIndex()) & 0xFFFFFF : 0xFFFFFF));
                }
            }
        }

        if (layers.isEmpty()) {
            layers.add(new Layer(model.getParticleIcon().contents().name().toString(), 0xFFFFFF));
        }
        return !model.usesBlockLight();
    }
    //#else
    private static Field layersField;
    private static Field countField;

    private static boolean collect(ItemStack stack, IntUnaryOperator tint, Set<Layer> layers) {
        final ItemStackRenderState state = new ItemStackRenderState();
        Minecraft.getInstance()
            .getItemModelResolver()
            .updateForTopItem(state, stack, ItemDisplayContext.GUI, Minecraft.getInstance().level, null, 0);

        final boolean flat = !state.usesBlockLight();

        try {
            if (layersField == null) {
                layersField = ItemStackRenderState.class.getDeclaredField("layers");
                layersField.setAccessible(true);
                countField = ItemStackRenderState.class.getDeclaredField("activeLayerCount");
                countField.setAccessible(true);
            }

            final ItemStackRenderState.LayerRenderState[] states = (ItemStackRenderState.LayerRenderState[]) layersField
                .get(state);

            for (int i = 0; i < countField.getInt(state); i++) {
                final IntList tints = states[i].tintLayers();

                for (BakedQuad quad : quads(states[i])) {
                    if (!flat && quad.direction() != Direction.UP && quad.direction() != Direction.NORTH
                        && quad.direction() != Direction.EAST) continue;

                    final int index = quad.materialInfo().tintIndex();
                    layers.add(
                        new Layer(
                            quad.materialInfo().sprite().contents().name().toString(),
                            quad.materialInfo().isTinted() && index < tints.size() ? tints.getInt(index) & 0xFFFFFF
                                : 0xFFFFFF));
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }

        if (layers.isEmpty() && !state.isEmpty()) {
            final var particle = state.pickParticleMaterial(RandomSource.create(42L));
            if (particle != null) {
                layers.add(new Layer(particle.sprite().contents().name().toString(), 0xFFFFFF));
            }
        }
        return flat;
    }
    //#endif

    //#if 26.1.2 26.2
    private static List<BakedQuad> quads(ItemStackRenderState.LayerRenderState layer)
        throws ReflectiveOperationException {
        return layer.prepareQuadList();
    }

    //#elif >=26.3
    private static Field quadsField;

    private static List<BakedQuad> quads(ItemStackRenderState.LayerRenderState layer)
        throws ReflectiveOperationException {
        if (quadsField == null) {
            quadsField = ItemStackRenderState.LayerRenderState.class.getDeclaredField("quads");
            quadsField.setAccessible(true);
        }
        return ((net.minecraft.client.resources.model.geometry.ItemQuads) quadsField.get(layer)).all();
    }

    //#endif
    /**
     * A flat icon is its layers laid over each other; a block is all its sides side by side. Each frame of an
     * animated texture gives one frame.
     */
    private static Supplier<TooltipPalette> read(List<Layer> layers, boolean flat) {
        final List<List<int[]>> images = new ArrayList<>();
        final List<Integer> tints = new ArrayList<>();
        int count = 0;

        for (Layer layer : layers) {
            final List<int[]> frames = frames(layer.sprite());
            if (frames == null) continue;

            images.add(frames);
            tints.add(layer.tint());
            count = Math.max(count, frames.size());
        }

        if (images.isEmpty()) return ItemColors.fromColor(layers.get(0).tint());

        final List<int[]> composed = new ArrayList<>(count);

        for (int f = 0; f < count; f++) {
            int size = 0;
            for (List<int[]> frames : images) {
                final int length = frames.get(f % frames.size()).length;
                size = flat ? Math.max(size, length) : size + length;
            }

            final int[] pixels = new int[size];
            int offset = 0;

            for (int i = 0; i < images.size(); i++) {
                final int[] source = images.get(i).get(f % images.get(i).size());

                for (int p = 0; p < source.length; p++) {
                    // Layers of different sizes are matched by their share of the texture.
                    final int at = flat ? (int) ((long) p * size / source.length) : offset + p;
                    final int color = multiply(source[p], tints.get(i));
                    if (!flat || (color >>> 24) > 25) pixels[at] = color;
                }
                if (!flat) offset += source.length;
            }

            composed.add(pixels);
        }

        return ItemColors.fromFrames(composed, 0xFFFFFF);
    }

    private static int multiply(int argb, int tint) {
        final int red = (argb >> 16 & 0xFF) * (tint >> 16 & 0xFF) / 255;
        final int green = (argb >> 8 & 0xFF) * (tint >> 8 & 0xFF) / 255;
        final int blue = (argb & 0xFF) * (tint & 0xFF) / 255;
        return argb & 0xFF000000 | red << 16 | green << 8 | blue;
    }

    /** The frames of a sprite's texture file, ARGB, or null. */
    private static List<int[]> frames(String sprite) {
        final int colon = sprite.indexOf(':');
        final var resource = Minecraft.getInstance()
            .getResourceManager()
            .getResource(Textures.id(sprite.substring(0, colon) + ":textures/" + sprite.substring(colon + 1) + ".png"));

        if (resource.isEmpty()) return null;

        try (InputStream stream = resource.get().open()) {
            final BufferedImage image = ImageIO.read(stream);
            if (image == null) return null;

            final int width = image.getWidth();
            final int height = Math.min(width, image.getHeight());
            final List<int[]> frames = new ArrayList<>();

            for (int top = 0; top + height <= image.getHeight(); top += height) {
                frames.add(PngPixels.argb(image, top, width, height));
            }
            return frames;
        } catch (Exception e) {
            return null;
        }
    }
}
