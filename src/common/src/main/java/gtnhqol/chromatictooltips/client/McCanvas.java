package gtnhqol.chromatictooltips.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import gtnhqol.chromatictooltips.core.Env;
import gtnhqol.chromatictooltips.core.TooltipTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
//#if <=1.21.1
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
//#else
import java.lang.reflect.Field;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2f;
//#endif
//#if >=26.4
import net.minecraft.client.gui.GuiPipeline;
//#elif >=26.1.2
import net.minecraft.client.renderer.RenderPipelines;
//#endif
//#if 26.1.2 26.2
import com.mojang.blaze3d.pipeline.RenderPipeline;
//#elif 26.3
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//#endif

/** The layout code's drawing calls, on the game's gui renderer. */
public final class McCanvas implements Env.Canvas {

    public static final McCanvas INSTANCE = new McCanvas();

    //#if <=1.21.1
    private GuiGraphics graphics;
    //#else
    private GuiGraphicsExtractor graphics;
    private GuiRenderState renderState;
    private static Field renderStateField;
    //#endif
    private int depth = 0;

    private McCanvas() {}

    public boolean isDrawing() {
        return this.graphics != null;
    }

    /** Starts drawing above everything the screen drew. */
    //#if <=1.21.1
    public void begin(GuiGraphics target) {
        this.graphics = target;
        this.depth = 0;
        target.flush();
        clearDepth();
        target.pose().pushPose();
        target.pose().translate(0, 0, 400);
    }

    /** 1.7.10 draws tooltips without the depth test: whatever comes later is on top. */
    private static void clearDepth() {
        RenderSystem.clear(256, Minecraft.ON_OSX);
    }

    public void end() {
        unwind();
        this.graphics.pose().popPose();
        this.graphics.flush();
        this.graphics = null;
    }
    //#else
    public void begin(GuiGraphicsExtractor target) {
        this.graphics = target;
        this.depth = 0;
        this.renderState = renderStateOf(target);
        target.nextStratum();
    }

    public void end() {
        unwind();
        this.graphics = null;
        this.renderState = null;
    }

    private static GuiRenderState renderStateOf(GuiGraphicsExtractor target) {
        try {
            if (renderStateField == null) {
                for (Field field : GuiGraphicsExtractor.class.getDeclaredFields()) {
                    if (field.getType() == GuiRenderState.class) {
                        field.setAccessible(true);
                        renderStateField = field;
                        break;
                    }
                }
            }
            return (GuiRenderState) renderStateField.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One quad; the game has no call that takes fractional corners and a color for each. */
    private record Quad(Matrix3x2f pose, float left, float top, float right, float bottom, int lt, int lb, int rt,
        int rb, TextureSetup textureSetup, boolean textured, float u0, float v0, float u1, float v1,
        ScreenRectangle bounds) implements GuiElementRenderState {

        @Override
        public void buildVertices(VertexConsumer consumer) {
            vertex(consumer, this.left, this.top, this.u0, this.v0, this.lt);
            vertex(consumer, this.left, this.bottom, this.u0, this.v1, this.lb);
            vertex(consumer, this.right, this.bottom, this.u1, this.v1, this.rb);
            vertex(consumer, this.right, this.top, this.u1, this.v0, this.rt);
        }

        private void vertex(VertexConsumer consumer, float x, float y, float u, float v, int color) {
            consumer.addVertexWith2DPose(this.pose, x, y);
            if (this.textured) consumer.setUv(u, v);
            consumer.setColor(color);
        }

        //#endif
        //#if >=26.4
        @Override
        public GuiPipeline pipeline() {
            return this.textured ? GuiPipeline.TEXTURED : GuiPipeline.DEFAULT;
        }
        //#elif >=26.1.2
        @Override
        public RenderPipeline pipeline() {
            return this.textured ? RenderPipelines.GUI_TEXTURED : RenderPipelines.GUI;
        }
        //#endif
        //#if >=26.1.2

        @Override
        public ScreenRectangle scissorArea() {
            return null;
        }
    }

    private void submit(double left, double top, double right, double bottom, int lt, int lb, int rt, int rb,
        TextureSetup setup, boolean textured, double u0, double v0, double u1, double v1) {
        final Matrix3x2f pose = new Matrix3x2f(this.graphics.pose());
        final int x = (int) Math.floor(left);
        final int y = (int) Math.floor(top);
        final ScreenRectangle bounds = new ScreenRectangle(x, y, (int) Math.ceil(right) - x,
            (int) Math.ceil(bottom) - y).transformMaxBounds(pose);

        this.renderState.addGuiElement(new Quad(pose, (float) left, (float) top, (float) right, (float) bottom, lt,
            lb, rt, rb, setup, textured, (float) u0, (float) v0, (float) u1, (float) v1, bounds));
    }
    //#endif

    @Override
    public void quad(double left, double top, double right, double bottom, int lt, int lb, int rt, int rb) {
        //#if <=1.21.1
        final VertexConsumer consumer = this.graphics.bufferSource().getBuffer(RenderType.gui());
        final Matrix4f pose = this.graphics.pose().last().pose();
        colorVertex(consumer, pose, left, top, lt);
        colorVertex(consumer, pose, left, bottom, lb);
        colorVertex(consumer, pose, right, bottom, rb);
        colorVertex(consumer, pose, right, top, rt);
        this.graphics.flush();
        //#else
        submit(left, top, right, bottom, lt, lb, rt, rb, TextureSetup.noTexture(), false, 0, 0, 0, 0);
        //#endif
    }

    //#if <=1.20.1
    private static void colorVertex(VertexConsumer consumer, Matrix4f pose, double x, double y, int color) {
        consumer.vertex(pose, (float) x, (float) y, 0).color(color >> 16 & 255, color >> 8 & 255, color & 255,
            color >>> 24).endVertex();
    }
    //#elif <=1.21.1
    private static void colorVertex(VertexConsumer consumer, Matrix4f pose, double x, double y, int color) {
        consumer.addVertex(pose, (float) x, (float) y, 0).setColor(color);
    }
    //#endif

    @Override
    public void texture(String texture, double x, double y, double width, double height, double u0, double v0,
        double u1, double v1, int color) {
        //#if <=1.20.1
        this.graphics.flush();
        RenderSystem.setShaderTexture(0, Textures.id(texture));
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.enableBlend();
        final Matrix4f pose = this.graphics.pose().last().pose();
        final BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        textureVertex(buffer, pose, x, y, u0, v0, color);
        textureVertex(buffer, pose, x, y + height, u0, v1, color);
        textureVertex(buffer, pose, x + width, y + height, u1, v1, color);
        textureVertex(buffer, pose, x + width, y, u1, v0, color);
        BufferUploader.drawWithShader(buffer.end());
        //#elif <=1.21.1
        this.graphics.flush();
        RenderSystem.setShaderTexture(0, Textures.id(texture));
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        final Matrix4f pose = this.graphics.pose().last().pose();
        final BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
            DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(pose, (float) x, (float) y, 0).setUv((float) u0, (float) v0).setColor(color);
        buffer.addVertex(pose, (float) x, (float) (y + height), 0).setUv((float) u0, (float) v1).setColor(color);
        buffer.addVertex(pose, (float) (x + width), (float) (y + height), 0).setUv((float) u1, (float) v1)
            .setColor(color);
        buffer.addVertex(pose, (float) (x + width), (float) y, 0).setUv((float) u1, (float) v0).setColor(color);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        //#else
        final var loaded = Minecraft.getInstance().getTextureManager().getTexture(Textures.id(texture));
        //#endif
        //#if >=26.4
        final TextureSetup setup = TextureSetup.singleTexture(loaded.textureView(), loaded.sampler());
        //#elif >=26.1.2
        final TextureSetup setup = TextureSetup.singleTexture(loaded.getTextureView(), loaded.getSampler());
        //#endif
        //#if >=26.1.2
        submit(x, y, x + width, y + height, color, color, color, color, setup, true, u0, v0, u1, v1);
        //#endif
    }

    //#if <=1.20.1
    private static void textureVertex(BufferBuilder buffer, Matrix4f pose, double x, double y, double u, double v,
        int color) {
        buffer.vertex(pose, (float) x, (float) y, 0)
            .color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24).uv((float) u, (float) v)
            .endVertex();
    }
    //#endif

    @Override
    public void text(String text, int x, int y, int color, boolean shadow, int[] colors) {
        // 1.7.10 draws a color without alpha as opaque.
        if ((color & 0xFC000000) == 0) color |= 0xFF000000;

        if (colors == null) {
            string(LegacyText.component(text), x, y, color, shadow);
            return;
        }

        if (shadow) {
            string(LegacyText.parse(text, colors, true), x + 1, y + 1, (color & 0xFCFCFC) >> 2 | color & 0xFF000000,
                false);
        }
        string(LegacyText.parse(text, colors, false), x, y, color, false);
    }

    private void string(Component text, int x, int y, int color, boolean shadow) {
        //#if <=1.21.1
        this.graphics.drawString(Minecraft.getInstance().font, text, x, y, color, shadow);
        this.graphics.flush();
        //#else
        this.graphics.text(Minecraft.getInstance().font, text, x, y, color, shadow);
        //#endif
    }

    @Override
    public void icon(TooltipTarget target) {
        if (target instanceof ItemTarget item) {
            //#if <=1.21.1
            this.graphics.renderItem(item.stack(), 0, 0);
            this.graphics.flush();
            clearDepth();
            //#else
            this.graphics.item(item.stack(), 0, 0);
            //#endif
        } else if (target instanceof FluidTarget fluid) {
            final ItemPalette.FluidLook look = ItemPalette.fluidLook(fluid.fluid());
            if (look.sprite() == null) return;
            //#if <=1.21.1
            final int tint = look.tint();
            this.graphics.blit(0, 0, 0, 16, 16, look.sprite(), (tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F,
                (tint & 255) / 255F, 1F);
            this.graphics.flush();
            //#elif >=26.4
            this.graphics.blitSprite(GuiPipeline.TEXTURED, look.sprite(), 0, 0, 16, 16, 0xFF000000 | look.tint());
            //#else
            this.graphics.blitSprite(RenderPipelines.GUI_TEXTURED, look.sprite(), 0, 0, 16, 16, 0xFF000000 | look.tint());
            //#endif
        }
    }

    /** Draws a tooltip part that is not plain text (a bundle's contents, a recipe preview, a sprite). */
    public void part(ClientTooltipComponent part, int x, int y) {
        if (this.graphics == null) return;
        final var font = Minecraft.getInstance().font;
        //#if <=1.21.1
        part.renderText(font, x, y, this.graphics.pose().last().pose(), this.graphics.bufferSource());
        this.graphics.flush();
        part.renderImage(font, x, y, this.graphics);
        this.graphics.flush();
        clearDepth();
        //#else
        part.extractText(this.graphics, font, x, y);
        part.extractImage(font, x, y, part.getWidth(font), part.getHeight(font), this.graphics);
        //#endif
    }

    @Override
    public void push() {
        //#if <=1.21.1
        this.graphics.pose().pushPose();
        //#else
        this.graphics.pose().pushMatrix();
        //#endif
        this.depth++;
    }

    @Override
    public void pop() {
        if (this.depth == 0) return;
        //#if <=1.21.1
        this.graphics.pose().popPose();
        //#else
        this.graphics.pose().popMatrix();
        //#endif
        this.depth--;
    }

    @Override
    public void unwind() {
        while (this.depth > 0) pop();
    }

    @Override
    public void translate(double x, double y) {
        //#if <=1.21.1
        this.graphics.pose().translate(x, y, 0);
        //#else
        this.graphics.pose().translate((float) x, (float) y);
        //#endif
    }

    @Override
    public void scale(double x, double y) {
        //#if <=1.21.1
        this.graphics.pose().scale((float) x, (float) y, 1);
        //#else
        this.graphics.pose().scale((float) x, (float) y);
        //#endif
    }

    @Override
    public void rotate(double degrees) {
        //#if <=1.21.1
        this.graphics.pose().mulPose(Axis.ZP.rotationDegrees((float) degrees));
        //#else
        this.graphics.pose().rotate((float) Math.toRadians(degrees));
        //#endif
    }
}
