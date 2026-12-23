package gtnhqol.chromatictooltips.core;

/** One "draw this tooltip" call (api/TooltipRequest). mouse is {x, y} or null for the real mouse. */
public class TooltipRequest {

    public final String context;
    public final TooltipTarget target;
    public final TooltipLines tooltip;
    public final int[] mouse;

    public TooltipRequest(String context, TooltipTarget target, TooltipLines tooltip, int[] mouse) {
        this.context = context;
        this.target = target != null ? target : TooltipTarget.EMPTY;
        this.tooltip = tooltip != null ? tooltip : new TooltipLines();
        this.mouse = mouse;
    }

    public TooltipRequest copy() {
        return new TooltipRequest(this.context, this.target, new TooltipLines(this.tooltip), this.mouse);
    }

    public boolean sameSubjectAs(TooltipRequest other) {
        if (other == null || this.target.isItem() != other.target.isItem()
            || this.target.isFluid() != other.target.isFluid()) {
            return false;
        }
        return !(this.target.isItem() || this.target.isFluid()) || this.target.sameSubject(other.target);
    }

    public boolean equivalentTo(TooltipRequest other) {
        if (!sameSubjectAs(other)) return false;
        if (this.target.stackAmount() != other.target.stackAmount()) return false;
        return this.target.equivalentTo(other.target) && this.tooltip.equals(other.tooltip);
    }
}
