package com.example.ae2lightoptimizer.client;

import com.mojang.serialization.MapCodec;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;

/** Recolors the installed AE2 assembler sprites at atlas load time. */
public final class RecurrenceEntropyRecrystallizerSprites implements SpriteSource {
    private static final int BREATH_FRAMES = 24;
    private static final MapCodec<RecurrenceEntropyRecrystallizerSprites> CODEC = MapCodec.unit(RecurrenceEntropyRecrystallizerSprites::new);
    private static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);
    public static void register(RegisterSpriteSourceTypesEvent event) {
        event.register(ResourceLocation.fromNamespaceAndPath("ae2lpt", "recurrence_entropy_recrystallizer"), TYPE);
    }

    @Override public SpriteSourceType type() { return TYPE; }

    @Override
    public void run(ResourceManager manager, Output output) {
        add(manager, output, "molecular_assembler", "frame_idle", false, false);
        add(manager, output, "molecular_assembler", "frame_active", false, true);
        add(manager, output, "molecular_assembler_lights", "core_idle", true, false);
        add(manager, output, "molecular_assembler_lights", "core_active", true, true);
    }

    private static void add(ResourceManager manager, Output output, String nativeName, String name,
            boolean core, boolean active) {
        var source = ResourceLocation.fromNamespaceAndPath("ae2", "textures/block/" + nativeName + ".png");
        var id = ResourceLocation.fromNamespaceAndPath("ae2lpt", "block/recurrence_entropy_recrystallizer/" + name);
        var original = manager.getResource(source).orElseThrow();
        output.add(id, loader -> {
            try (var input = original.open(); var bytes = new ByteArrayOutputStream()) {
                var sprite = recolor(ImageIO.read(input), core, active);
                ImageIO.write(sprite, "png", bytes);
                byte[] png = bytes.toByteArray();
                var metadata = active ? ResourceMetadata.fromJsonStream(new ByteArrayInputStream(
                        ("{\"animation\":{\"frametime\":2,\"interpolate\":true,\"width\":" + sprite.getWidth()
                                + ",\"height\":" + sprite.getHeight() / BREATH_FRAMES + "}}")
                                .getBytes(StandardCharsets.UTF_8))) : ResourceMetadata.EMPTY;
                return loader.loadSprite(id, new Resource(original.source(), () -> new ByteArrayInputStream(png),
                        () -> metadata));
            } catch (IOException e) {
                throw new UncheckedIOException("Could not recolor assembler sprite " + source, e);
            }
        });
    }

    private static BufferedImage recolor(BufferedImage texture, boolean core, boolean active) {
        int width = texture.getWidth();
        int height = core ? Math.min(width, texture.getHeight()) : texture.getHeight();
        int frames = active ? BREATH_FRAMES : 1;
        var result = new BufferedImage(width, height * frames, BufferedImage.TYPE_INT_ARGB);
        var original = texture.getRGB(0, 0, width, height, null, 0, width);
        for (int frame = 0; frame < frames; frame++) {
            double pulse = (1 + Math.cos(2 * Math.PI * frame / frames)) * 0.5;
            var pixels = original.clone();
            for (int i = 0; i < pixels.length; i++) {
                int argb = pixels[i];
                int alpha = argb >>> 24;
                int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
                if (alpha == 0 || (!core && Math.min(r, Math.min(g, b)) >= 160)) continue;
                // Keep a visible gap from the original white frame even at the peak.
                int shade = (int) Math.round(32 + 132 * pulse) + (core ? 14 : (r + g + b) / 15);
                if (core) alpha = Math.min(255, alpha * 2);
                pixels[i] = alpha << 24 | shade << 16 | shade << 8 | shade;
            }
            result.setRGB(0, frame * height, width, height, pixels, 0, width);
        }
        return result;
    }
}
