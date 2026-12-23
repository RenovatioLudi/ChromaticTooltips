package gtnhqol.chromatictooltips.fabric.mixin;

//#if <=1.21.1
import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.chromatictooltips.ChromaticTooltips;
import java.util.Map;
//#endif
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
//#if <=1.21.1
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#endif

/**
 * Up to 1.21.1 vanilla gives each key to one mapping only. Other mods use Z too (zoom, a larger minimap), so the page
 * keys must not take a key away: the other mapping keeps the table entry. The page keys are read from the keyboard
 * itself and work without it. From 26.1 on every mapping of a key is told, and this mixin does nothing.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    //#if <=1.21.1

    @Shadow @Final private static Map<String, KeyMapping> ALL;
    @Shadow @Final private static Map<InputConstants.Key, KeyMapping> MAP;
    @Shadow private InputConstants.Key key;

    @Unique
    private static boolean chromatictooltips$isPageKey(KeyMapping mapping) {
        return mapping != null && (ChromaticTooltips.KEY_NEXT_PAGE.equals(mapping.getName())
            || ChromaticTooltips.KEY_PREVIOUS_PAGE.equals(mapping.getName()));
    }

    /** Hands the key to another mapping that wants it, before the game looks up whom to tell. */
    @Unique
    private static void chromatictooltips$yield(InputConstants.Key pressed) {
        if (!chromatictooltips$isPageKey(MAP.get(pressed))) return;
        // The last one found, as the game's own table would hold without the page keys.
        KeyMapping last = null;
        for (KeyMapping other : ALL.values()) {
            if (!chromatictooltips$isPageKey(other) && ((KeyMappingMixin) (Object) other).key.equals(pressed)) {
                last = other;
            }
        }
        if (last != null) MAP.put(pressed, last);
    }

    @Inject(method = "click", at = @At("HEAD"), require = 0)
    private static void chromatictooltips$click(InputConstants.Key pressed, CallbackInfo ci) {
        chromatictooltips$yield(pressed);
    }

    @Inject(method = "set", at = @At("HEAD"), require = 0)
    private static void chromatictooltips$set(InputConstants.Key changed, boolean down, CallbackInfo ci) {
        chromatictooltips$yield(changed);
    }
    //#endif
}
