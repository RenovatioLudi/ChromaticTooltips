package gtnhqol.chromatictooltips.core;

import java.util.Locale;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

/** Keyframe animation of a box or decorator (util/TooltipTransform). */
public class TooltipTransform {

    public static class Keyframe {

        public static final Keyframe LAST_KEYFRAME = new Keyframe(100, 0f, 0f, 1f, 0f);

        public final int progress;
        public final float translateX;
        public final float translateY;
        public final float scale;
        public final float rotate;

        public Keyframe(int progress, float translateX, float translateY, float scale, float rotate) {
            this.progress = progress;
            this.translateX = translateX;
            this.translateY = translateY;
            this.scale = scale;
            this.rotate = rotate;
        }
    }

    protected enum Origin {

        START(0.0),
        CENTER(0.5),
        END(1.0);

        protected final double value;

        Origin(double value) {
            this.value = value;
        }

        public static Origin fromString(String str) {
            switch (str.toLowerCase(Locale.ROOT)) {
                case "start":
                case "left":
                case "top":
                    return START;
                case "center":
                    return CENTER;
                case "end":
                case "right":
                case "bottom":
                    return END;
                default:
                    return START;
            }
        }
    }

    protected static final Map<String, Function<Float, Float>> TIMING_FUNCTIONS = new HashMap<>();

    static {
        TIMING_FUNCTIONS.put("linear", TransformFunction::linear);
        TIMING_FUNCTIONS.put("easeIn", TransformFunction::easeIn);
        TIMING_FUNCTIONS.put("easeOut", TransformFunction::easeOut);
        TIMING_FUNCTIONS.put("easeInOut", TransformFunction::easeInOut);
    }

    protected float delay;
    protected float duration;
    protected int iterationCount;
    protected Function<Float, Float> timingFunction;
    protected boolean pingPong;
    protected final List<Keyframe> keyframes = new ArrayList<>();
    protected Origin originInline;
    protected Origin originBlock;

    public TooltipTransform(TooltipStyle transformStyle) {
        this.delay = transformStyle.getAsFloat("delay", 0);
        this.duration = transformStyle.getAsFloat("duration", 1_000);
        this.iterationCount = transformStyle.getAsInt("iterationCount", 1);
        this.pingPong = transformStyle.getAsBoolean("pingPong", false);
        this.timingFunction = TIMING_FUNCTIONS
            .getOrDefault(transformStyle.getAsString("function", "linear"), TIMING_FUNCTIONS.get("linear"));

        for (JsonElement e : transformStyle.getAsJsonArray("keyframes", new JsonArray())) {
            if (e != null && e.isJsonObject()) {
                final TooltipStyle keyframe = new TooltipStyle(e.getAsJsonObject());
                this.keyframes.add(
                    new Keyframe(
                        keyframe.getAsInt("progress", 0),
                        keyframe.getAsFloat("translateX", 0f),
                        keyframe.getAsFloat("translateY", 0f),
                        keyframe.getAsFloat("scale", 1f),
                        keyframe.getAsFloat("rotate", 0f)));
            }
        }

        this.originInline = Origin.fromString(
            transformStyle.getAsString("originInline", transformStyle.getAsString("origin.inline", "center")));
        this.originBlock = Origin.fromString(
            transformStyle.getAsString("originBlock", transformStyle.getAsString("origin.block", "center")));

        if (this.keyframes.isEmpty() || this.keyframes.get(this.keyframes.size() - 1).progress != 100) {
            this.keyframes.add(Keyframe.LAST_KEYFRAME);
        }
    }

    public boolean isAnimated() {
        return !Config.transformDisabled && this.keyframes.size() > 1;
    }

    public void pushTransformMatrix(double x, double y, double width, double height, long startTime) {
        Env.canvas.push();

        final Keyframe frame = getCurrentKeyframe(startTime);
        final double originX = width * this.originInline.value;
        final double originY = height * this.originBlock.value;

        Env.canvas.translate(x + frame.translateX, y + frame.translateY);
        Env.canvas.translate(originX, originY);
        if (frame.scale != 1f) {
            Env.canvas.scale(frame.scale, frame.scale);
        }
        if (frame.rotate != 0f) {
            Env.canvas.rotate(frame.rotate);
        }
        Env.canvas.translate(-originX, -originY);
    }

    public void popTransformMatrix() {
        Env.canvas.pop();
    }

    public Keyframe getCurrentKeyframe(long startTime) {
        float time = Env.millis.getAsLong() - startTime - this.delay;

        if (time < 0) {
            return this.keyframes.get(0);
        }

        time = computeTimeFraction(time);
        Keyframe a = this.keyframes.get(0);
        Keyframe b = this.keyframes.get(this.keyframes.size() - 1);

        for (int i = 0; i < this.keyframes.size() - 1; i++) {
            if (time >= this.keyframes.get(i).progress && time <= this.keyframes.get(i + 1).progress) {
                a = this.keyframes.get(i);
                b = this.keyframes.get(i + 1);
                break;
            }
        }

        float local = (time - a.progress) / ((float) Math.max(1, b.progress - a.progress));

        if (this.timingFunction != null) {
            local = this.timingFunction.apply(local);
        }

        return new Keyframe(
            (int) time,
            lerp(a.translateX, b.translateX, local),
            lerp(a.translateY, b.translateY, local),
            lerp(a.scale, b.scale, local),
            lerp(a.rotate, b.rotate, local));
    }

    private float computeTimeFraction(float time) {
        time = time / this.duration;

        if (this.iterationCount > 0 && time >= this.iterationCount) {
            return this.iterationCount % 2 == 1 ? 100f : 0f;
        }

        final int intTime = (int) time;

        if (this.pingPong && intTime % 2 == 1) {
            time = 1 - (time - intTime);
        } else {
            time = time - intTime;
        }

        return time * 100;
    }

    private float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
