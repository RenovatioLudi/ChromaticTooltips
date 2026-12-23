package gtnhqol.chromatictooltips.core;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/** Everything the layout code needs from the game. The Minecraft side fills this in; tests use fakes. */
public final class Env {

    /** Text measurement of legacy strings (formatting codes included). */
    public interface Font {
        int stringWidth(String text);

        /** Word wrap keeping formatting codes across lines. Each line must take at least one character, at any width. */
        List<String> wrap(String text, int width);
    }

    /** Immediate-mode drawing in the coordinates of the current transform. */
    public interface Canvas {
        /** A quad with one color per corner: left-top, left-bottom, right-top, right-bottom. */
        void quad(double left, double top, double right, double bottom, int lt, int lb, int rt, int rb);

        /** A textured quad; u/v are fractions of the texture. */
        void texture(String texture, double x, double y, double width, double height, double u0, double v0,
            double u1, double v1, int color);

        /** colors: the 32 entry legacy color table when a style changed it, else null. */
        void text(String text, int x, int y, int color, boolean shadow, int[] colors);

        /** Draws the item or fluid of the target as a 16x16 icon at 0,0. */
        void icon(TooltipTarget target);

        void push();

        void pop();

        void translate(double x, double y);

        void scale(double x, double y);

        void rotate(double degrees);

        /** Closes every push still open, after a tooltip failed halfway through drawing. */
        default void unwind() {}
    }

    public interface Screen {
        int guiScale();

        int scaledWidth();

        int scaledHeight();

        int framebufferWidth();

        int framebufferHeight();

        /** Mouse position in gui coordinates. */
        int mouseX();

        int mouseY();

        boolean shiftDown();

        /** Ctrl, or Command on macOS. */
        boolean ctrlDown();

        boolean altDown();
    }

    public static final int FONT_HEIGHT = 9;

    public static Font font;
    public static Canvas canvas;
    public static Screen screen;
    /** translate(full language key, format arguments), like 1.7.10's translateToLocalFormatted. */
    public static BiFunction<String, Object[], String> lang = (key, args) -> key;
    /** True when the language has the key. */
    public static java.util.function.Predicate<String> hasLang = key -> false;
    /** Width and height of a texture, or null when it does not exist. */
    public static java.util.function.Function<String, int[]> textureSize = path -> null;
    public static LongSupplier millis = System::currentTimeMillis;
    public static LongSupplier nanos = System::nanoTime;
    public static Consumer<String> warn = message -> {};
    /** Display names of the page keys; empty when unbound. */
    public static java.util.function.Supplier<String> nextPageKey = () -> "";
    public static java.util.function.Supplier<String> previousPageKey = () -> "";

    private Env() {}
}
