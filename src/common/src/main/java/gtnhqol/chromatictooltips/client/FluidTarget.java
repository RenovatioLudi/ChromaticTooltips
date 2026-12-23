package gtnhqol.chromatictooltips.client;

import java.util.function.Supplier;

import gtnhqol.chromatictooltips.ChromaticTooltips;
import gtnhqol.chromatictooltips.core.Config;
import gtnhqol.chromatictooltips.core.TooltipTarget;
import gtnhqol.chromatictooltips.core.color.TooltipPalette;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;

/**
 * A fluid a recipe viewer lists.
 *
 * @param name   the viewer's name for it, which is its tooltip's first line
 * @param amount millibuckets in a recipe, or 0 in the viewer's list, where the original has no amount
 */
public record FluidTarget(Fluid fluid, String name, long amount) implements TooltipTarget {

    @Override
    public boolean isFluid() {
        return true;
    }

    @Override
    public String displayName() {
        return "§b" + this.name;
    }

    @Override
    public long stackAmount() {
        return this.amount;
    }

    @Override
    public String idSuffix() {
        final int id = BuiltInRegistries.FLUID.getId(this.fluid);
        return Config.itemId.isEnabled() && id != 0 ? String.format(" #%04d", id) : "";
    }

    @Override
    public boolean sameSubject(TooltipTarget other) {
        return other instanceof FluidTarget target && target.fluid == this.fluid;
    }

    @Override
    public boolean equivalentTo(TooltipTarget other) {
        return equals(other);
    }

    @Override
    public String registryName() {
        return BuiltInRegistries.FLUID.getKey(this.fluid).toString();
    }

    @Override
    public String modName() {
        return ChromaticTooltips.platform().modName(BuiltInRegistries.FLUID.getKey(this.fluid).getNamespace());
    }

    @Override
    public long smoothKey() {
        return Long.MIN_VALUE | BuiltInRegistries.FLUID.getId(this.fluid);
    }

    @Override
    public Supplier<TooltipPalette> paletteSource() {
        return ItemPalette.fluid(registryName(), ChromaticTooltips.platform().fluidTint(this.fluid));
    }
}
