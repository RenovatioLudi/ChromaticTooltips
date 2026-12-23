package gtnhqol.chromatictooltips.core.color;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import gtnhqol.chromatictooltips.core.Env;

/**
 * Picks a tooltip's colors from the pixels of an item or fluid texture (util/color/ItemColorExtractor). Animated or
 * pulsing when the frames differ.
 */
public final class ItemColors {

    private ItemColors() {}

    /**
     * @param frames ARGB pixels of each animation frame, at least one
     * @param tint   multiplied into every pixel, 0xFFFFFF for none
     */
    public static Supplier<TooltipPalette> fromFrames(List<int[]> frames, int tint) {
        final List<Tones> tones = new ArrayList<>();
        final int step = Math.max(1, frames.size() / 12);

        for (int f = 0; f < frames.size(); f += step) {
            final Tones frame = analyzePixelBuffer(frames.get(f), tint);
            if (frame != null) tones.add(frame);
        }

        return tones.isEmpty() ? fromColor(tint) : new PaletteEntry(tones);
    }

    /** For things without pixels to read. */
    public static Supplier<TooltipPalette> fromColor(int rgb) {
        final float[] hsv = rgbToHsv(rgb);
        return new PaletteEntry(Tones.single(hsv[0], hsv[1], hsv[2]));
    }

    private static final class Tones {

        final float h1, s1, v1, h2, s2, v2;
        final boolean neutral;

        private Tones(float h1, float s1, float v1, float h2, float s2, float v2) {
            this.h1 = h1;
            this.s1 = s1;
            this.v1 = v1;
            this.h2 = h2;
            this.s2 = s2;
            this.v2 = v2;
            this.neutral = TooltipPalette.isNeutral(s1, v1, s2, v2);
        }

        static Tones single(float h, float s, float v) {
            return new Tones(h, s, v, wrapHue(h + 0.085f), s, Math.max(0.25f, v * 0.85f));
        }

        static Tones twoTone(float h1, float s1, float v1, float h2, float s2, float v2) {
            return new Tones(h1, s1, v1, h2, s2, v2);
        }

        static Tones lerp(Tones a, Tones b, float t) {
            if (t <= 0.002f) return a;
            if (t >= 0.998f) return b;
            return new Tones(
                lerpHue(a.h1, b.h1, t),
                a.s1 + (b.s1 - a.s1) * t,
                a.v1 + (b.v1 - a.v1) * t,
                lerpHue(a.h2, b.h2, t),
                a.s2 + (b.s2 - a.s2) * t,
                a.v2 + (b.v2 - a.v2) * t);
        }

        TooltipPalette toPalette() {
            return TooltipPalette.fromTones(h1, s1, v1, h2, s2, v2);
        }
    }

    private static final class PaletteEntry implements Supplier<TooltipPalette> {

        private static final long PERIOD_MS = 5500L;

        final Tones primary;
        final Tones secondary;

        PaletteEntry(Tones single) {
            this.primary = single;
            this.secondary = null;
        }

        PaletteEntry(List<Tones> frames) {
            final Tones first = frames.get(0);
            Tones mostDifferent = first;
            float maxDist = 0f;

            for (int i = 1; i < frames.size(); i++) {
                final Tones candidate = frames.get(i);
                if (candidate.neutral != first.neutral) continue;

                float dh = Math.abs(candidate.h1 - first.h1);
                if (dh > 0.5f) dh = 1.0f - dh;
                final float dist = dh * 2.0f + Math.abs(candidate.s1 - first.s1) * 0.4f
                    + Math.abs(candidate.v1 - first.v1) * 0.3f;

                if (dist > maxDist) {
                    maxDist = dist;
                    mostDifferent = candidate;
                }
            }

            if (maxDist < 0.10f) {
                Tones best = first;
                float bestScore = best.s1 * best.v1;

                for (Tones frame : frames) {
                    final float score = frame.s1 * frame.v1;
                    if (score > bestScore) {
                        bestScore = score;
                        best = frame;
                    }
                }

                this.primary = best;
                this.secondary = null;
            } else {
                this.primary = first;
                this.secondary = Tones.lerp(first, mostDifferent, Math.min(1.0f, 0.38f / maxDist));
            }
        }

        @Override
        public TooltipPalette get() {
            if (this.secondary == null) {
                return this.primary.toPalette();
            }

            final double phase = (Env.millis.getAsLong() % PERIOD_MS) / (double) PERIOD_MS;
            final float wave = (float) (0.5 - 0.5 * Math.cos(phase * 2.0 * Math.PI));
            return Tones.lerp(this.primary, this.secondary, wave)
                .toPalette();
        }
    }

    private static Tones analyzePixelBuffer(int[] pixels, int tint) {
        final float tintR = ((tint >> 16) & 0xFF) / 255.0f;
        final float tintG = ((tint >> 8) & 0xFF) / 255.0f;
        final float tintB = (tint & 0xFF) / 255.0f;

        final double[] binScore = new double[12];
        final double[] binWeight = new double[12];
        final double[] binR = new double[12];
        final double[] binG = new double[12];
        final double[] binB = new double[12];

        double totalR = 0, totalG = 0, totalB = 0, totalWeight = 0, chromaticWeight = 0;
        int opaqueCount = 0;
        int chromaticCount = 0;
        final float[] hsv = new float[3];

        for (int argb : pixels) {
            final int alpha = (argb >>> 24) & 0xFF;
            if (alpha < 36) continue;

            final int ri = Math.min(255, Math.round((((argb >> 16) & 0xFF) / 255.0f) * tintR * 255f));
            final int gi = Math.min(255, Math.round((((argb >> 8) & 0xFF) / 255.0f) * tintG * 255f));
            final int bi = Math.min(255, Math.round(((argb & 0xFF) / 255.0f) * tintB * 255f));

            Color.RGBtoHSB(ri, gi, bi, hsv);
            final float h = hsv[0];
            final float s = hsv[1];
            final float v = hsv[2];
            final float chroma = s * v;

            if (v < 0.08f) continue;
            opaqueCount++;

            float weight = (alpha / 255.0f) * (0.35f + chroma * 1.15f) * (0.40f + v * 0.60f);
            if (v > 0.94f && s < 0.08f) {
                weight *= 0.20f;
            }

            totalR += ri * weight;
            totalG += gi * weight;
            totalB += bi * weight;
            totalWeight += weight;

            if (chroma >= 0.060f && s >= 0.09f) {
                chromaticCount++;
                chromaticWeight += weight;
                final int bin = Math.min(11, (int) (h * 12.0f));
                binScore[bin] += weight;
                binWeight[bin] += weight;
                binR[bin] += ri * weight;
                binG[bin] += gi * weight;
                binB[bin] += bi * weight;
            }
        }

        if (totalWeight <= 0.001 || opaqueCount == 0) {
            return null;
        }

        int bestBin = -1;
        double bestClusterScore = 0;

        for (int i = 0; i < 12; i++) {
            if (binWeight[i] <= 0) continue;
            final double cluster = binScore[(i + 11) % 12] * 0.5 + binScore[i] + binScore[(i + 1) % 12] * 0.5;
            if (bestBin == -1 || cluster > bestClusterScore) {
                bestBin = i;
                bestClusterScore = cluster;
            }
        }

        final float areaCoverage = chromaticCount / (float) opaqueCount;

        if (bestBin != -1 && areaCoverage >= 0.08f && chromaticWeight >= totalWeight * 0.10) {
            double w1 = 0, r1 = 0, g1 = 0, b1 = 0;

            for (int d = -1; d <= 1; d++) {
                final int idx = (bestBin + d + 12) % 12;
                w1 += binWeight[idx];
                r1 += binR[idx];
                g1 += binG[idx];
                b1 += binB[idx];
            }

            if (w1 > 0.001) {
                final float[] hsv1 = Color.RGBtoHSB(clamp255(r1 / w1), clamp255(g1 / w1), clamp255(b1 / w1), null);
                final float coverageScale = Math.min(1.0f, areaCoverage / 0.22f);
                final float finalS1 = hsv1[1] * (0.45f + 0.55f * coverageScale);

                int secondBin = -1;

                for (int i = 0; i < 12; i++) {
                    int dist = Math.abs(i - bestBin);
                    if (dist > 6) dist = 12 - dist;
                    if (dist >= 2 && binScore[i] > 0 && (secondBin == -1 || binScore[i] > binScore[secondBin])) {
                        secondBin = i;
                    }
                }

                if (secondBin != -1 && binScore[secondBin] >= binScore[bestBin] * 0.22) {
                    final double w2 = binWeight[secondBin];
                    final float[] hsv2 = Color.RGBtoHSB(
                        clamp255(binR[secondBin] / w2),
                        clamp255(binG[secondBin] / w2),
                        clamp255(binB[secondBin] / w2),
                        null);
                    return Tones.twoTone(
                        hsv1[0],
                        finalS1,
                        hsv1[2],
                        hsv2[0],
                        hsv2[1] * (0.45f + 0.55f * coverageScale),
                        hsv2[2]);
                }

                return Tones.single(hsv1[0], finalS1, hsv1[2]);
            }
        }

        Color.RGBtoHSB(
            clamp255(totalR / totalWeight),
            clamp255(totalG / totalWeight),
            clamp255(totalB / totalWeight),
            hsv);
        return Tones.single(0.60f, 0.0f, hsv[2]);
    }

    private static int clamp255(double value) {
        return Math.min(255, Math.max(0, (int) Math.round(value)));
    }

    private static float[] rgbToHsv(int rgb) {
        return Color.RGBtoHSB((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, null);
    }

    private static float wrapHue(float h) {
        return h - (float) Math.floor(h);
    }

    private static float lerpHue(float h1, float h2, float t) {
        float diff = h2 - h1;
        if (diff > 0.5f) diff -= 1.0f;
        if (diff < -0.5f) diff += 1.0f;
        return wrapHue(h1 + diff * t);
    }

}
