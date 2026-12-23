package gtnhqol.chromatictooltips.core;

public class TooltipSpacing {

    public static final TooltipSpacing ZERO = new TooltipSpacing(new int[] { 0, 0, 0, 0 });

    public final int top;
    public final int right;
    public final int bottom;
    public final int left;

    public TooltipSpacing(int[] values) {
        this.top = values[0];
        this.right = values[1];
        this.bottom = values[2];
        this.left = values[3];
    }

    public int getTop() {
        return this.top;
    }

    public int getRight() {
        return this.right;
    }

    public int getBottom() {
        return this.bottom;
    }

    public int getLeft() {
        return this.left;
    }

    public int getInline() {
        return this.left + this.right;
    }

    public int getBlock() {
        return this.top + this.bottom;
    }
}
