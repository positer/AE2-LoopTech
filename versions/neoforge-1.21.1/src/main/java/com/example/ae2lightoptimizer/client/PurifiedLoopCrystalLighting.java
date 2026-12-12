package com.example.ae2lightoptimizer.client;

import java.awt.image.BufferedImage;
import java.util.HashMap;

/** Applies independent lighting to the sprite supplied by the resource manager. */
final class PurifiedLoopCrystalLighting {
    private PurifiedLoopCrystalLighting() {}

    // Lighting-only profile along the vertical axis at each phase; no crystal pixels or silhouette.
    private static final double[][] SWEEP = {
        {0,.10,0,0,0,0,0,0,0,0,0,0,0,0,0,0},
        {0,.28,.18,.14,0,0,0,0,0,0,0,0,0,0,0,0},
        {0,0,.14,.23,.60,.40,.15,0,0,0,0,0,0,0,0,0},
        {0,0,0,0,.14,.40,.60,.50,.20,0,0,0,0,0,0,0},
        {0,0,0,0,0,0,0,.20,.50,.60,.40,0,0,0,0,0},
        {0,0,0,0,0,0,0,0,0,.14,.40,.60,0,.20,0,0},
        {0,0,0,0,0,0,0,0,0,0,0,.40,0,.40,.40,0},
        {0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0}
    };

    static String animationMetadata(int size) {
        return "{\"animation\":{\"frametime\":2,\"interpolate\":false,\"width\":" + size
                + ",\"height\":" + size + ",\"frames\":[0,1,2,3,4,5,6,7,6,5,4,3,2,1]}}";
    }

    static BufferedImage animate(BufferedImage base, BufferedImage key, BufferedImage palette) {
        int size = base.getWidth();
        if (size != base.getHeight() || size > 512
                || key.getWidth() != palette.getWidth() || key.getHeight() != palette.getHeight()) {
            throw new IllegalArgumentException("Unexpected Crystal Science sprite or palette dimensions");
        }
        var colors = new HashMap<Integer, Integer>();
        for (int y = 0; y < key.getHeight(); y++) {
            for (int x = 0; x < key.getWidth(); x++) {
                int from = key.getRGB(x, y);
                if ((from >>> 24) != 0) colors.put(from & 0xffffff, palette.getRGB(x, y));
            }
        }
        var result = new BufferedImage(size, size * SWEEP.length, BufferedImage.TYPE_INT_ARGB);
        int[] pixels = base.getRGB(0, 0, size, size, null, 0, size);
        for (int frame = 0; frame < SWEEP.length; frame++) {
            int[] out = pixels.clone();
            for (int y = 0; y < size; y++) {
                double row = SWEEP[frame][y * 16 / size];
                for (int x = 0; x < size; x++) {
                    int argb = pixels[y * size + x];
                    int alpha = argb >>> 24;
                    if (alpha == 0) {
                        out[y * size + x] = 0;
                        continue;
                    }
                    int mapped = colors.getOrDefault(argb & 0xffffff, argb);
                    double horizontal = Math.abs((2.0 * x + 1) / size - 1);
                    double intensity = row * (1 - 0.22 * horizontal);
                    int r = towardsWhite(mapped >> 16 & 255, intensity);
                    int g = towardsWhite(mapped >> 8 & 255, intensity);
                    int b = towardsWhite(mapped & 255, intensity);
                    out[y * size + x] = alpha << 24 | r << 16 | g << 8 | b;
                }
            }
            result.setRGB(0, frame * size, size, size, out, 0, size);
        }
        return result;
    }

    private static int towardsWhite(int color, double intensity) {
        return color + (int) Math.round((255 - color) * intensity);
    }
}
