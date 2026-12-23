package gtnhqol.chromatictooltips.core.enricher;

import java.util.EnumSet;
import java.util.function.LongFunction;

import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.EnricherPlace;
import gtnhqol.chromatictooltips.core.NumberFormat;
import gtnhqol.chromatictooltips.core.TextUtil;
import gtnhqol.chromatictooltips.core.TooltipContext;
import gtnhqol.chromatictooltips.core.TooltipLines;
import gtnhqol.chromatictooltips.core.TooltipModifier;
import gtnhqol.chromatictooltips.core.TooltipRegistry;
import gtnhqol.chromatictooltips.core.TooltipTarget;

/** "Count: 200 = 3 * 64 + 8" while Shift is held (enricher/StackSizeEnricher). */
public class StackSizeEnricher implements TooltipRegistry.Enricher {

    /** The original splits fluid amounts into ingots. */
    private static final int FLUID_UNIT = 144;

    @Override
    public String sectionId() {
        return "stacksize";
    }

    @Override
    public EnricherPlace place() {
        return EnricherPlace.BODY;
    }

    @Override
    public EnumSet<TooltipModifier> mode() {
        return EnumSet.of(TooltipModifier.SHIFT);
    }

    @Override
    public TooltipLines build(TooltipContext context) {
        final TooltipTarget target = context.getTarget();

        if (!Config.stackAmount.isEnabled() || !target.isItem() && !target.isFluid()) {
            return null;
        }

        long amount = target.stackAmount();

        if (Config.includeContainerInventory && target.isItem() && target.containerAmount() > 0) {
            amount = target.containerAmount();
        }

        final TooltipLines lines = new TooltipLines();

        if (target.isItem()) {
            final int maxStackSize = target.maxStackSize();

            if (amount > 1 && (!Config.hideWhenBelowMaxStackSize || amount > maxStackSize
                || amount != target.stackAmount())) {
                lines.line(format(amount, maxStackSize, "enricher.stacksize.item", StackSizeEnricher::number));
            }

            if (target.isFluidContainer() && target.fluidAmount() > 0) {
                final long fluid = target.fluidAmount();

                if (amount > 1) {
                    lines.line(
                        format(amount * fluid, FLUID_UNIT, "enricher.stacksize.fluid", StackSizeEnricher::fluid));
                }
                lines.line(format(fluid, FLUID_UNIT, "enricher.stacksize.container", StackSizeEnricher::fluid));
            }
        } else if (amount > 0 && (!Config.hideWhenBelowMaxStackSize || amount > FLUID_UNIT)) {
            lines.line(format(amount, FLUID_UNIT, "enricher.stacksize.fluid", StackSizeEnricher::fluid));
        }

        return lines;
    }

    private static String format(long amount, long maxStackSize, String key, LongFunction<String> value) {
        if (amount <= maxStackSize || maxStackSize == 1) {
            return TextUtil.translate(key, value.apply(amount));
        }

        final long remainder = amount % maxStackSize;
        final long units = amount / maxStackSize;

        if (remainder > 0) {
            return TextUtil.translate(
                key + ".full",
                value.apply(amount),
                number(units),
                value.apply(maxStackSize),
                value.apply(remainder));
        }
        return TextUtil.translate(key + ".short", value.apply(amount), number(units), value.apply(maxStackSize));
    }

    private static String number(long value) {
        return NumberFormat.formatNumberCompact(value, Config.itemCompactThreshold);
    }

    private static String fluid(long value) {
        return NumberFormat.formatFluidCompact(value, Config.fluidCompactThreshold);
    }
}
