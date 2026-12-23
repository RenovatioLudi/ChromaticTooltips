package gtnhqol.chromatictooltips.client;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import gtnhqol.chromatictooltips.ChromaticTooltips;
import gtnhqol.chromatictooltips.core.TooltipTarget;

/**
 * NEI Rewrite's keys for the thing under the mouse, for the list shown while Alt is held. GTNH fills that list from
 * NEI's handlers. NEI is optional and older releases have no such call, so it is looked up by name.
 */
public final class NeiHotkeys {

    private static boolean looked;
    private static Method getHotkeys;
    private static Method keys;
    private static Method text;

    private NeiHotkeys() {}

    public static void fill(TooltipTarget target, Map<String, String> hotkeys) {
        if (!looked) {
            looked = true;
            find();
        }
        if (getHotkeys == null) return;

        try {
            for (Object hotkey : (List<?>) getHotkeys.invoke(null)) {
                hotkeys.put((String) keys.invoke(hotkey), (String) text.invoke(hotkey));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            getHotkeys = null;
            ChromaticTooltips.LOGGER.warn("Cannot read NEI's hotkeys", e);
        }
    }

    private static void find() {
        try {
            final Method method = Class.forName("codechicken.nei.api.API").getMethod("getHotkeys");
            final Class<?> hotkey = Class.forName("codechicken.nei.api.Hotkey");

            keys = hotkey.getMethod("keys");
            text = hotkey.getMethod("text");
            getHotkeys = method;
        } catch (ClassNotFoundException | NoSuchMethodException e) {
            // No NEI, or one without the call.
        } catch (RuntimeException | LinkageError e) {
            ChromaticTooltips.LOGGER.warn("Cannot read NEI's hotkeys", e);
        }
    }
}
