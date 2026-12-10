package com.example.ae2lightoptimizer.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import javax.imageio.ImageIO;

/** Layers the simulator symbol over the installed AE2 controller face and lamp frames. */
public final class LoopControllerSprite implements SpriteSource {
    private static final MapCodec<LoopControllerSprite> CODEC = MapCodec.unit(LoopControllerSprite::new);
    private static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);
    public static void register(net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent event) {
        event.register(ResourceLocation.fromNamespaceAndPath("ae2lpt", "loop_controller"), TYPE);
    }
    @Override public SpriteSourceType type() { return TYPE; }

    private static final ResourceLocation SYMBOL = ResourceLocation.fromNamespaceAndPath(
            "ae2lpt", "textures/block/loop_world_simulator/display_on.png");

    @Override public void run(ResourceManager manager, Output output) {
        var symbol = manager.getResource(SYMBOL).orElseThrow();
        for (String name : new String[]{
                "controller", "controller_powered", "controller_lights", "controller_conflict",
                "controller_column", "controller_column_powered", "controller_column_lights", "controller_column_conflict",
                "controller_inside_a", "controller_inside_a_powered", "controller_inside_b", "controller_inside_b_powered",
                "controller_inside_a_online", "controller_inside_b_online", "controller_core_lights"
        }) {
            String nativeTexture = switch (name) {
                case "controller_inside_a_online", "controller_inside_b_online" -> name.substring(0, name.length() - 7);
                case "controller_core_lights" -> "controller_lights";
                default -> name;
            };
            var source = ResourceLocation.fromNamespaceAndPath("ae2", "textures/block/" + nativeTexture + ".png");
            var id = ResourceLocation.fromNamespaceAndPath("ae2lpt", "block/loop_me_controller/" + name);
            var original = manager.getResource(source).orElseThrow();
            output.add(id, loader -> {
                try (var input = original.open(); var mask = symbol.open(); var bytes = new ByteArrayOutputStream()) {
                    var rendered = overlay(ImageIO.read(input), ImageIO.read(mask), name);
                    ImageIO.write(rendered, "png", bytes);
                    byte[] png = bytes.toByteArray();
                    return loader.loadSprite(id, new Resource(original.source(),
                            () -> new ByteArrayInputStream(png), original::metadata));
                } catch (IOException e) {
                    throw new UncheckedIOException("Could not layer the loop controller symbol on " + source, e);
                }
            });
        }
    }

    private static BufferedImage overlay(BufferedImage texture, BufferedImage symbol, String name) {
        if (texture == null || symbol == null) throw new IllegalArgumentException("Missing controller texture image");
        int width = texture.getWidth();
        int height = texture.getHeight();
        var pixels = texture.getRGB(0, 0, width, height, null, 0, width);
        var result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        if (!name.equals("controller_core_lights")) {
            result.setRGB(0, 0, width, height, pixels, 0, width);
        }
        int start = width / 4;
        int end = width - start;
        boolean lamp = name.endsWith("_lights") || name.endsWith("_conflict");
        boolean powered = name.endsWith("_powered") || name.endsWith("_online");
        int center = powered ? 0xff202632 : 0xff363f4e;

        for (int frameY = 0; frameY + width <= texture.getHeight(); frameY += width) {
            int highlight = lamp ? firstLampPixel(texture, width, frameY) : powered ? 0xff566a69 : 0xff95a4ad;
            for (int y = start; y < end; y++) {
                for (int x = start; x < end; x++) {
                    // The source glyph occupies the central 8 pixels of the simulator display.
                    int sx = (4 + (x - start) * 8 / (end - start)) * symbol.getWidth() / 16;
                    int sy = (4 + (y - start) * 8 / (end - start)) * symbol.getHeight() / 16;
                    int pixel = symbol.getRGB(sx, sy);
                    boolean mark = (pixel >>> 24) != 0 && (pixel >> 8 & 255) >= 95;
                    // The native full-bright quad is coplanar with the casing. Leave a cutout
                    // at each powered symbol pixel so the casing cannot cover that light.
                    int color = center;
                    if (lamp) color = mark ? highlight : 0;
                    else if (mark) color = powered ? 0 : highlight;
                    result.setRGB(x, frameY + y, color);
                }
            }
        }
        return result;
    }

    private static int firstLampPixel(BufferedImage texture, int width, int frameY) {
        for (int y = 0; y < width; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = texture.getRGB(x, frameY + y);
                if ((pixel >>> 24) != 0) return pixel;
            }
        }
        return 0;
    }
}
