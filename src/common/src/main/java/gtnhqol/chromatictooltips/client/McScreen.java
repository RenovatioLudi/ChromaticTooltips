package gtnhqol.chromatictooltips.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

import gtnhqol.chromatictooltips.core.Env;
import net.minecraft.client.Minecraft;

/** Window size, mouse position and modifier keys. */
public final class McScreen implements Env.Screen {

    private static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    private static Window window() {
        return Minecraft.getInstance().getWindow();
    }

    public static boolean isKeyDown(int key) {
        //#if <=1.21.1
        return InputConstants.isKeyDown(window().getWindow(), key);
        //#elif <=26.2
        return InputConstants.isKeyDown(window(), key);
        //#else
        return InputConstants.isKeyDown(key);
        //#endif
    }

    @Override
    public int guiScale() {
        return Math.max(1, (int) window().getGuiScale());
    }

    @Override
    public int scaledWidth() {
        return window().getGuiScaledWidth();
    }

    @Override
    public int scaledHeight() {
        return window().getGuiScaledHeight();
    }

    @Override
    public int framebufferWidth() {
        return window().getWidth();
    }

    @Override
    public int framebufferHeight() {
        return window().getHeight();
    }

    @Override
    public int mouseX() {
        //#if <=1.21.1
        final Window window = window();
        return (int) (Minecraft.getInstance().mouseHandler.xpos() * window.getGuiScaledWidth()
            / window.getScreenWidth());
        //#else
        return (int) Minecraft.getInstance().mouseHandler.getScaledXPos(window());
        //#endif
    }

    @Override
    public int mouseY() {
        //#if <=1.21.1
        final Window window = window();
        return (int) (Minecraft.getInstance().mouseHandler.ypos() * window.getGuiScaledHeight()
            / window.getScreenHeight());
        //#else
        return (int) Minecraft.getInstance().mouseHandler.getScaledYPos(window());
        //#endif
    }

    @Override
    public boolean shiftDown() {
        return isKeyDown(InputConstants.KEY_LSHIFT) || isKeyDown(InputConstants.KEY_RSHIFT);
    }

    @Override
    public boolean ctrlDown() {
        if (MAC) {
            //#if <=1.21.1
            return isKeyDown(InputConstants.KEY_LWIN) || isKeyDown(InputConstants.KEY_RWIN);
            //#elif <=26.2
            return isKeyDown(InputConstants.KEY_LSUPER) || isKeyDown(InputConstants.KEY_RSUPER);
            //#else
            return isKeyDown(InputConstants.KEY_LGUI) || isKeyDown(InputConstants.KEY_RGUI);
            //#endif
        }
        return isKeyDown(InputConstants.KEY_LCONTROL) || isKeyDown(InputConstants.KEY_RCONTROL);
    }

    @Override
    public boolean altDown() {
        return isKeyDown(InputConstants.KEY_LALT) || isKeyDown(InputConstants.KEY_RALT);
    }
}
