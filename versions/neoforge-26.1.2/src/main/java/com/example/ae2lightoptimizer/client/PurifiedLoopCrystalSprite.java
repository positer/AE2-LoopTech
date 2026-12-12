package com.example.ae2lightoptimizer.client;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.slf4j.Logger;

/** Displays the installed Crystal Science source with LoopTech's local silver sweep. */
public final class PurifiedLoopCrystalSprite implements SpriteSource {
    private static final Logger LOG = LogUtils.getLogger();
    private static final MapCodec<PurifiedLoopCrystalSprite> CODEC = MapCodec.unit(PurifiedLoopCrystalSprite::new);
    private static final Identifier ID = id("ae2lpt", "item/purified_loop_crystal");
    private static final Identifier SOURCE = id("ae2cs", "textures/item/purified_certus_quartz_crystal.png");
    private static final Identifier KEY = id("ae2lpt", "textures/palette/crystal_science_key.png");
    private static final Identifier SILVER = id("ae2lpt", "textures/palette/loop_silver.png");
    private static final Identifier FALLBACK = id("ae2lpt", "textures/item/loop_crystal.png");

    public static void register(RegisterSpriteSourcesEvent event) {
        event.register(id("ae2lpt", "purified_loop_crystal"), CODEC);
    }

    @Override public MapCodec<? extends SpriteSource> codec() { return CODEC; }

    private static Identifier id(String namespace, String path) {
        return Identifier.fromNamespaceAndPath(namespace, path);
    }

    @Override
    public void run(ResourceManager manager, Output output) {
        var source = manager.getResource(SOURCE);
        var key = manager.getResource(KEY);
        var palette = manager.getResource(SILVER);
        var fallback = manager.getResource(FALLBACK);
        if (source.isEmpty() || key.isEmpty() || palette.isEmpty()) {
            fallback.ifPresent(resource -> output.add(ID, resource));
            return;
        }
        var original = source.get();
        output.add(ID, loader -> {
            try (var bytes = new ByteArrayOutputStream()) {
                var sheet = PurifiedLoopCrystalLighting.animate(read(original), read(key.get()), read(palette.get()));
                if (!ImageIO.write(sheet, "png", bytes)) throw new IOException("No PNG writer");
                byte[] png = bytes.toByteArray();
                var metadata = ResourceMetadata.fromJsonStream(new ByteArrayInputStream(
                        PurifiedLoopCrystalLighting.animationMetadata(sheet.getWidth()).getBytes(StandardCharsets.UTF_8)));
                return loader.loadSprite(ID, new Resource(original.source(), () -> new ByteArrayInputStream(png),
                        () -> metadata));
            } catch (IOException | IllegalArgumentException e) {
                LOG.warn("Could not render installed Crystal Science sprite {}; using the regular Loop Crystal", SOURCE, e);
                return fallback.map(resource -> loader.loadSprite(ID, resource)).orElse(null);
            }
        });
    }

    private static BufferedImage read(Resource resource) throws IOException {
        try (var input = resource.open()) {
            var image = ImageIO.read(input);
            if (image == null) throw new IOException("Unreadable PNG");
            return image;
        }
    }

}
