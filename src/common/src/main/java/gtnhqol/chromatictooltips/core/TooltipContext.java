package gtnhqol.chromatictooltips.core;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Supplier;

import gtnhqol.chromatictooltips.core.color.PaletteSmoother;
import gtnhqol.chromatictooltips.core.color.TooltipPalette;
import gtnhqol.chromatictooltips.core.component.ITooltipComponent;
import gtnhqol.chromatictooltips.core.component.SectionComponent;

/** One tooltip being shown: its lines, sections, pages and position (api/TooltipContext). */
public class TooltipContext {

    protected final TooltipTarget target;
    protected TooltipPalette palette = TooltipPalette.DEFAULT;
    protected Supplier<TooltipPalette> paletteSource = null;
    protected boolean paletteStale = false;
    protected PaletteSmoother paletteSmoother = new PaletteSmoother();

    protected long animationStartTime;
    protected final String context;
    protected List<ITooltipComponent> contextTooltip = new ArrayList<>();
    protected final List<SectionComponent> sections = new ArrayList<>();
    protected final EnumSet<TooltipModifier> supportedModifiers = EnumSet.noneOf(TooltipModifier.class);
    protected TooltipModifier activeModifier = TooltipModifier.NONE;
    protected int scaleFactor = 1;

    protected final TooltipRenderer renderer;
    protected int revision = 0;

    protected List<SectionComponent> pagedComponents = null;
    protected Dimension tooltipSize;
    protected int lastRevision = 0;
    protected int currentPage = 0;

    public TooltipContext(TooltipRequest request, TooltipRenderer renderer) {
        this.renderer = renderer;
        this.context = request.context;
        this.animationStartTime = Env.millis.getAsLong();
        this.target = request.target;

        this.contextTooltip = request.tooltip.build(this);
        this.scaleFactor = tooltipScale();
    }

    public TooltipContext(TooltipRequest request, TooltipContext previousContext) {
        this(request, previousContext.renderer);
        this.animationStartTime = previousContext.animationStartTime;
        this.currentPage = previousContext.currentPage;
        this.palette = previousContext.palette;

        this.paletteSource = previousContext.paletteSource;
        this.paletteSmoother = previousContext.paletteSmoother;
    }

    public static int tooltipScale() {
        return Math.max(1, Env.screen.guiScale() + Config.scaleFactor);
    }

    public String getContextName() {
        return this.context;
    }

    public long getAnimationStartTime() {
        return this.animationStartTime;
    }

    public TooltipRenderer getRenderer() {
        return this.renderer;
    }

    public void setScaleFactor(int scaleFactor) {
        if (this.scaleFactor != scaleFactor) {
            this.scaleFactor = scaleFactor;
            this.revision++;
        }
    }

    public int getScaleFactor() {
        return this.scaleFactor;
    }

    public TooltipTarget getTarget() {
        return this.target;
    }

    public TooltipPalette getPalette() {
        if (this.paletteStale) {
            this.paletteStale = false;

            if (this.paletteSource == null) {
                this.paletteSource = this.target.paletteSource();
            }

            final TooltipPalette current = this.paletteSource != null ? this.paletteSource.get()
                : TooltipPalette.DEFAULT;

            this.palette = this.paletteSmoother.smooth(this.target.smoothKey(), current)
                .withTime((Env.millis.getAsLong() - this.animationStartTime) / 1000f);
        }

        return this.palette;
    }

    public void updatePalette() {
        this.paletteStale = true;
    }

    public void supportModifiers(TooltipModifier... modifiers) {
        if (this.supportedModifiers.addAll(Arrays.asList(modifiers))) {
            this.revision++;
        }
    }

    public EnumSet<TooltipModifier> getSupportedModifiers() {
        return this.supportedModifiers;
    }

    public TooltipModifier getActiveModifier() {
        return this.activeModifier;
    }

    public void setActiveModifier(TooltipModifier activeModifier) {
        if (this.activeModifier != activeModifier) {
            this.activeModifier = activeModifier;
            this.revision++;
        }
    }

    public List<ITooltipComponent> getContextTooltip() {
        return Collections.unmodifiableList(this.contextTooltip);
    }

    public List<SectionComponent> getSections() {
        return Collections.unmodifiableList(this.sections);
    }

    public SectionComponent getSection(String sectionId) {
        for (SectionComponent section : this.sections) {
            if (section.getSectionId().equals(sectionId)) {
                return section;
            }
        }
        return null;
    }

    public void addSection(String sectionId, List<ITooltipComponent> components) {
        if (components == null || components.isEmpty()) return;
        this.sections.add(new SectionComponent(sectionId, this.renderer.getSectionBox(sectionId), components));
        this.revision++;
    }

    public int getRevision() {
        return this.revision;
    }

    public boolean isEmpty() {
        return this.sections.isEmpty();
    }

    public SectionComponent getActivePageComponent() {
        if (this.pagedComponents == null || this.lastRevision != this.revision) {
            this.pagedComponents = this.renderer.paginateTooltip(this);
            this.lastRevision = this.revision;
            this.currentPage = Math.max(0, Math.min(this.currentPage, this.pagedComponents.size() - 1));
            this.tooltipSize = null;
        }

        return this.pagedComponents.isEmpty() ? null : this.pagedComponents.get(this.currentPage);
    }

    public boolean nextTooltipPage() {
        if (getActivePageComponent() != null
            && this.currentPage != (this.currentPage = (this.currentPage + 1) % this.pagedComponents.size())) {
            this.tooltipSize = null;
            return true;
        }
        return false;
    }

    public boolean previousTooltipPage() {
        if (getActivePageComponent() != null
            && this.currentPage != (this.currentPage = (this.currentPage - 1 + this.pagedComponents.size())
                % this.pagedComponents.size())) {
            this.tooltipSize = null;
            return true;
        }
        return false;
    }

    public Dimension getTooltipSize() {
        if (this.tooltipSize == null) {
            final SectionComponent section = getActivePageComponent();

            if (section == null) {
                return null;
            }

            final double scaleShift = (double) this.scaleFactor / Env.screen.guiScale();

            this.tooltipSize = new Dimension(
                (int) Math.ceil(section.getWidth() * scaleShift),
                (int) Math.ceil(section.getHeight() * scaleShift));
        }

        return this.tooltipSize;
    }

    public void drawAtMousePosition(int mouseX, int mouseY) {
        // The original's isEmpty check comes after positioning; a context without any section has no size.
        if (isEmpty() || getTooltipSize() == null) return;
        final int[] position = prepareTooltipPosition(mouseX, mouseY);
        drawAt(position[0], position[1]);
    }

    public void drawAt(int x, int y) {
        if (!isEmpty()) {
            this.renderer.draw(this, x, y);
        }
    }

    /** {x, y} of the tooltip next to the mouse. */
    public int[] prepareTooltipPosition(int mouseX, int mouseY) {
        final int screenWidth = Env.screen.scaledWidth();
        final int screenHeight = Env.screen.scaledHeight();
        final float scaleShift = (float) this.scaleFactor / Env.screen.guiScale();
        final Dimension size = getTooltipSize();
        final int offsetMain = (int) (this.renderer.getMainAxisOffset() * scaleShift);
        final int offsetCross = (int) (this.renderer.getCrossAxisOffset() * scaleShift);
        final int[] right = { mouseX + offsetMain, mouseY + offsetCross };

        if (right[0] + size.width <= screenWidth) {
            right[1] = clamp(right[1], 0, screenHeight - size.height);
            return right;
        }

        final int[] left = { mouseX - size.width - offsetMain, mouseY + offsetCross };

        if (left[0] >= 0) {
            left[1] = clamp(left[1], 0, screenHeight - size.height);
            return left;
        }

        final int[] bottom = { mouseX + offsetCross, mouseY + offsetMain };

        if (bottom[1] + size.height <= screenHeight) {
            bottom[0] = clamp(bottom[0], 0, screenWidth - size.width);
            return bottom;
        }

        final int[] top = { mouseX + offsetCross, mouseY - size.height - offsetMain };

        if (top[1] >= 0) {
            top[0] = clamp(top[0], 0, screenWidth - size.width);
            return top;
        }

        // more space on right side
        if (mouseX < screenWidth - mouseX) {
            right[1] = clamp(right[1], 0, screenHeight - size.height);
            right[0] = clamp(right[0], 0, screenWidth - size.width);
            return right;
        } else {
            left[1] = clamp(left[1], 0, screenHeight - size.height);
            left[0] = clamp(left[0], 0, screenWidth - size.width);
            return left;
        }
    }

    protected int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(value, max));
    }
}
