package gtnhqol.chromatictooltips.core;

/** The settings of the original mod (GeneralConfig, EnricherConfig, StackAmountConfig), same names and defaults. */
public final class Config {

    public enum Visibility {
        OFF,
        ALWAYS,
        EXTENDED;

        public boolean isEnabled() {
            return this == ALWAYS || this == EXTENDED && Config.advancedItemTooltips.getAsBoolean();
        }
    }

    /** The game's F3+H setting. */
    public static java.util.function.BooleanSupplier advancedItemTooltips = () -> false;

    // general
    public static boolean enabledResourcePackThemes = true;
    public static boolean transformDisabled = false;
    public static String[] tooltipBlacklistLines = new String[0];
    public static int scaleFactor = 0;
    public static int maxWidth = 0;
    public static int tooltipShowUpDelay = 0;

    // enricher
    public static Visibility hotkeys = Visibility.ALWAYS;
    public static Visibility attributeModifierIcons = Visibility.ALWAYS;
    public static Visibility stackAmount = Visibility.ALWAYS;
    public static Visibility burnTime = Visibility.ALWAYS;
    public static Visibility foodStats = Visibility.ALWAYS;
    public static Visibility foodEffects = Visibility.ALWAYS;
    public static Visibility durability = Visibility.ALWAYS;
    public static Visibility oreDictionary = Visibility.ALWAYS;
    public static Visibility enchantmentIcons = Visibility.ALWAYS;
    public static Visibility enchantmentHint = Visibility.ALWAYS;
    public static Visibility keyboardModifiers = Visibility.ALWAYS;
    public static Visibility modInfo = Visibility.ALWAYS;
    public static Visibility itemId = Visibility.EXTENDED;

    // stackamount
    public static boolean includeContainerInventory = true;
    public static boolean hideWhenBelowMaxStackSize = true;
    public static int itemCompactThreshold = 6;
    public static int fluidCompactThreshold = 9;

    // number formatting (GTNHLib's defaults)
    public static boolean useForgeFluidMillibuckets = true;

    private Config() {}
}
