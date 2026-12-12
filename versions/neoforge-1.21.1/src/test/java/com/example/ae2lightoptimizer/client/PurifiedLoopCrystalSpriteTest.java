package com.example.ae2lightoptimizer.client;

import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PurifiedLoopCrystalSpriteTest {
    @Test
    void installedPixelsStayTransparentAndSilverHighlightSweepsInTheNewPhase() {
        var source = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 1; x < 15; x++) source.setRGB(x, y, 0x80406080);
        }
        var key = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        var palette = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        key.setRGB(0, 0, 0xff406080);
        palette.setRGB(0, 0, 0xff777777);
        var sheet = PurifiedLoopCrystalLighting.animate(source, key, palette);
        assertEquals(16, sheet.getWidth());
        assertEquals(128, sheet.getHeight());
        for (int f = 0; f < 8; f++) for (int y = 0; y < 16; y++) {
            assertEquals(0, sheet.getRGB(0, f * 16 + y));
            assertEquals(0x80, sheet.getRGB(8, f * 16 + y) >>> 24);
        }
        assertEquals(0x80777777, sheet.getRGB(8, 7 * 16 + 4));
        assertTrue((sheet.getRGB(8, 2 * 16 + 4) & 255) > (sheet.getRGB(8, 2 * 16 + 11) & 255));
        assertTrue((sheet.getRGB(8, 5 * 16 + 11) & 255) > (sheet.getRGB(8, 5 * 16 + 4) & 255));
        assertEquals(0x80406080, source.getRGB(8, 4));
        var a = JsonParser.parseString(PurifiedLoopCrystalLighting.animationMetadata(16)).getAsJsonObject().getAsJsonObject("animation");
        assertEquals(2, a.get("frametime").getAsInt());
        assertFalse(a.get("interpolate").getAsBoolean());
        assertEquals(16, a.get("width").getAsInt());
        assertEquals(16, a.get("height").getAsInt());
        assertEquals("[0,1,2,3,4,5,6,7,6,5,4,3,2,1]", a.getAsJsonArray("frames").toString());
    }
}
