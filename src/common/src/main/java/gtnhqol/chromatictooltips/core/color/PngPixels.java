package gtnhqol.chromatictooltips.core.color;

import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.awt.image.Raster;

/** A texture's pixels as the game reads them. */
public final class PngPixels {

    private PngPixels() {}

    /** The pixels of one frame as ARGB. */
    public static int[] argb(BufferedImage image, int top, int width, int height) {
        // Java takes the grays of a grayscale file for linear light and brightens them when asked for RGB; the game
        // uses the numbers in the file.
        if (image.getColorModel() instanceof IndexColorModel
            || image.getColorModel().getColorSpace().getType() != ColorSpace.TYPE_GRAY) {
            return image.getRGB(0, top, width, height, null, 0, width);
        }

        final Raster raster = image.getRaster();
        final int bits = raster.getSampleModel().getSampleSize(0);
        final int max = (1 << bits) - 1;
        final boolean alpha = raster.getNumBands() > 1;
        final int[] pixels = new int[width * height];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                final int gray = raster.getSample(x, top + y, 0) * 255 / max;
                final int opacity = alpha ? raster.getSample(x, top + y, 1) * 255 / max : 255;
                pixels[y * width + x] = opacity << 24 | gray << 16 | gray << 8 | gray;
            }
        }
        return pixels;
    }
}
