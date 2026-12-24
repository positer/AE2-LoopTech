package com.example.ae2lightoptimizer.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class LoopPatternProviderProviderContractTest {
    private static final String ID = "loop_pattern_provider_provider";
    private static final List<String> STATES = List.of("offline", "online", "broadcasting");
    private static final List<String> FACINGS = List.of("north", "south", "east", "west");
    private static final Set<String> EMISSIVE_NAMES = Set.of(
            "fluix_crystal_core", "emitter_tip",
            "ring_north", "ring_south", "ring_west", "ring_east");
    private static final List<String> TEXTURES = List.of(
            "me_broadcaster_base.png",
            "me_broadcaster_chassis.png",
            "me_broadcaster_front_offline.png",
            "me_broadcaster_front_online.png",
            "me_broadcaster_front_broadcasting.png",
            "me_broadcaster_core_offline.png",
            "me_broadcaster_core_online.png",
            "me_broadcaster_core_broadcasting.png");
    private static final List<String> LANG_KEYS = List.of(
            "block.ae2lpt.loop_pattern_provider_provider",
            "gui.ae2lpt.broadcaster.channels",
            "gui.ae2lpt.broadcaster.channel_default",
            "gui.ae2lpt.broadcaster.channel_header",
            "gui.ae2lpt.broadcaster.add_channel.tooltip",
            "gui.ae2lpt.broadcaster.add_member.tooltip",
            "gui.ae2lpt.broadcaster.remove_channel.tooltip",
            "gui.ae2lpt.broadcaster.picker.title",
            "gui.ae2lpt.broadcaster.picker.search",
            "gui.ae2lpt.broadcaster.filter.unbound_only",
            "gui.ae2lpt.broadcaster.filter.all",
            "gui.ae2lpt.broadcaster.scope.unbound",
            "gui.ae2lpt.broadcaster.scope.current",
            "gui.ae2lpt.broadcaster.scope.other_channel",
            "gui.ae2lpt.broadcaster.scope.other_broadcaster",
            "gui.ae2lpt.broadcaster.page",
            "gui.ae2lpt.broadcaster.targets.summary",
            "gui.ae2lpt.broadcaster.clear",
            "gui.ae2lpt.broadcaster.status.online",
            "gui.ae2lpt.broadcaster.status.offline",
            "gui.ae2lpt.broadcaster.empty",
            "gui.ae2lpt.broadcaster.prev",
            "gui.ae2lpt.broadcaster.next",
            "gui.ae2lpt.broadcaster.terminal",
            "gui.ae2lpt.broadcaster.terminal_named",
            "gui.ae2lpt.broadcaster.hide.on",
            "gui.ae2lpt.broadcaster.hide.off",
            "gui.ae2lpt.broadcaster.hide.tooltip",
            "gui.ae2lpt.broadcaster.manage",
            "gui.ae2lpt.broadcaster.manage_title",
            "gui.ae2lpt.broadcaster.remove",
            "gui.ae2lpt.broadcaster.unbind",
            "gui.ae2lpt.broadcaster.confirm_clear",
            "gui.ae2lpt.broadcaster.rename",
            "gui.ae2lpt.broadcaster.rename.tooltip",
            "gui.ae2lpt.broadcaster.rename.placeholder",
            "gui.ae2lpt.broadcaster.rename.save",
            "gui.ae2lpt.broadcaster.rename.reset",
            "gui.ae2lpt.broadcaster.rename.cancel",
            "gui.ae2lpt.broadcaster.blocked",
            "gui.ae2lpt.broadcaster.incompatible",
            "gui.ae2lpt.broadcaster.family.standard",
            "gui.ae2lpt.broadcaster.family.advanced",
            "gui.ae2lpt.broadcaster.family.factory",
            "gui.ae2lpt.broadcaster.family.embedded",
            "gui.ae2lpt.broadcaster.family.registered",
            "gui.ae2lpt.broadcaster.family.virtual",
            "gui.ae2lpt.broadcaster.family.assembler",
            "gui.ae2lpt.broadcaster.family.starweb",
            "gui.ae2lpt.broadcaster.family.unknown");

    @Test
    void shipsTwelveBlockstateVariantsAndItemDefinition() throws IOException {
        JsonObject blockstate = readJson("assets/ae2lpt/blockstates/" + ID + ".json");
        JsonObject variants = blockstate.getAsJsonObject("variants");
        assertEquals(12, variants.size());
        for (String facing : FACINGS) {
            for (String state : STATES) {
                String key = "facing=" + facing + ",state=" + state;
                assertTrue(variants.has(key), "Missing variant " + key);
            }
        }
        JsonObject itemModel = readJson("assets/ae2lpt/models/item/" + ID + ".json");
        assertEquals("ae2lpt:block/" + ID + "_online", itemModel.get("parent").getAsString());
        JsonObject itemDef = readJson("assets/ae2lpt/items/" + ID + ".json");
        assertEquals("ae2lpt:item/" + ID, itemDef.getAsJsonObject("model").get("model").getAsString());
    }

    @Test
    void shipsAllThreeStateModelsTexturesAndEmissiveFlags() throws IOException {
        for (String tex : TEXTURES) {
            assertNotNull(resource("assets/ae2lpt/textures/block/" + ID + "/" + tex), "Missing texture " + tex);
        }
        for (String state : STATES) {
            JsonObject model = readJson("assets/ae2lpt/models/block/" + ID + "_" + state + ".json");
            assertFalse(model.has("render_type"), state + " model should not declare legacy render_type");
            int emissiveCount = 0;
            for (JsonElement elem : model.getAsJsonArray("elements")) {
                JsonObject obj = elem.getAsJsonObject();
                String name = obj.has("name") ? obj.get("name").getAsString() : "";
                if (!state.equals("offline") && EMISSIVE_NAMES.contains(name)) {
                    assertFalse(obj.get("shade").getAsBoolean(), state + "/" + name + " must set shade=false");
                    assertEquals(15, obj.get("light_emission").getAsInt(), state + "/" + name + " light_emission");
                    JsonObject faces = obj.getAsJsonObject("faces");
                    assertTrue(faces.size() > 0);
                    for (var entry : faces.entrySet()) {
                        JsonObject data = entry.getValue().getAsJsonObject().getAsJsonObject("neoforge_data");
                        assertNotNull(data, state + "/" + name + "/" + entry.getKey() + " missing neoforge_data");
                        assertEquals(15, data.get("light_emission").getAsInt());
                    }
                    emissiveCount++;
                }
            }
            if (!state.equals("offline")) {
                assertEquals(EMISSIVE_NAMES.size(), emissiveCount, state + " emissive cube count mismatch");
            }
        }
    }

    @Test
    void modelRemovesAntennaBafflesAndEnforcesV4Symmetry() throws IOException {
        for (String obsolete : List.of(
                "me_broadcaster_petals_offline.png",
                "me_broadcaster_petals_online.png",
                "me_broadcaster_petals_broadcasting.png")) {
            assertFalse(resource("assets/ae2lpt/textures/block/" + ID + "/" + obsolete) != null,
                    "Obsolete baffle texture must be removed: " + obsolete);
        }
        for (String state : STATES) {
            JsonObject model = readJson("assets/ae2lpt/models/block/" + ID + "_" + state + ".json");
            JsonObject texRefs = model.getAsJsonObject("textures");
            Map<String, BufferedImage> images = new HashMap<>();
            for (var entry : texRefs.entrySet()) {
                String ref = entry.getValue().getAsString().replace("ae2lpt:", "assets/ae2lpt/textures/") + ".png";
                URL url = resource(ref);
                assertNotNull(url, "Missing texture " + ref);
                try (var in = url.openStream()) {
                    images.put("#" + entry.getKey(), ImageIO.read(in));
                }
            }
            JsonArray elems = model.getAsJsonArray("elements");
            assertTrue(elems.size() <= 20, state + " cube count should be minimal (<=20), got " + elems.size());
            Set<String> boxes = new HashSet<>();
            Set<String> axisVoxels = new HashSet<>();
            for (JsonElement e : elems) {
                JsonObject obj = e.getAsJsonObject();
                String name = obj.get("name").getAsString().toLowerCase();
                assertFalse(name.contains("petal") || name.contains("stop"), state + " forbidden baffle/stop: " + name);
                JsonArray f = obj.getAsJsonArray("from");
                JsonArray t = obj.getAsJsonArray("to");
                int fx = f.get(0).getAsInt(), fy = f.get(1).getAsInt(), fz = f.get(2).getAsInt();
                int tx = t.get(0).getAsInt(), ty = t.get(1).getAsInt(), tz = t.get(2).getAsInt();
                boxes.add(fx + "," + fy + "," + fz + "->" + tx + "," + ty + "," + tz);
                if (!obj.has("rotation")) {
                    for (int x = fx; x < tx; x++) {
                        for (int y = fy; y < ty; y++) {
                            for (int z = fz; z < tz; z++) {
                                axisVoxels.add(x + "," + y + "," + z);
                            }
                        }
                    }
                }
                JsonObject faces = obj.getAsJsonObject("faces");
                for (String side : List.of("north", "south", "west", "east")) {
                    JsonObject fd = faces.getAsJsonObject(side);
                    BufferedImage img = images.get(fd.get("texture").getAsString());
                    JsonArray uv = fd.getAsJsonArray("uv");
                    int u0 = uv.get(0).getAsInt(), v0 = uv.get(1).getAsInt();
                    int u1 = uv.get(2).getAsInt(), v1 = uv.get(3).getAsInt();
                    for (int y = v0; y < v1; y++) {
                        for (int x = u0; x < u1; x++) {
                            int mx = u1 - 1 - (x - u0);
                            assertEquals(img.getRGB(x, y), img.getRGB(mx, y),
                                    state + "/" + name + "." + side + " not horizontally symmetric at row " + y);
                        }
                    }
                }
                if (fx + tx == 16 && fz + tz == 16 && (tx - fx) == (tz - fz)) {
                    for (String side : List.of("up", "down")) {
                        JsonObject fd = faces.getAsJsonObject(side);
                        BufferedImage img = images.get(fd.get("texture").getAsString());
                        JsonArray uv = fd.getAsJsonArray("uv");
                        int u0 = uv.get(0).getAsInt(), v0 = uv.get(1).getAsInt();
                        int u1 = uv.get(2).getAsInt(), v1 = uv.get(3).getAsInt();
                        int w = u1 - u0;
                        for (int j = 0; j < w; j++) {
                            for (int i = 0; i < w; i++) {
                                int p = img.getRGB(u0 + i, v0 + j);
                                assertEquals(p, img.getRGB(u0 + (w - 1 - i), v0 + j),
                                        state + "/" + name + "." + side + " failed σx");
                                assertEquals(p, img.getRGB(u0 + i, v0 + (w - 1 - j)),
                                        state + "/" + name + "." + side + " failed σz");
                            }
                        }
                    }
                }
            }
            for (JsonElement e : elems) {
                JsonObject obj = e.getAsJsonObject();
                JsonArray f = obj.getAsJsonArray("from");
                JsonArray t = obj.getAsJsonArray("to");
                int fx = f.get(0).getAsInt(), fy = f.get(1).getAsInt(), fz = f.get(2).getAsInt();
                int tx = t.get(0).getAsInt(), ty = t.get(1).getAsInt(), tz = t.get(2).getAsInt();
                String mx = (16 - tx) + "," + fy + "," + fz + "->" + (16 - fx) + "," + ty + "," + tz;
                String mz = fx + "," + fy + "," + (16 - tz) + "->" + tx + "," + ty + "," + (16 - fz);
                assertTrue(boxes.contains(mx), state + " missing σx mirror for " + obj.get("name"));
                assertTrue(boxes.contains(mz), state + " missing σz mirror for " + obj.get("name"));
            }
            for (String v : axisVoxels) {
                String[] parts = v.split(",");
                int x = Integer.parseInt(parts[0]), y = Integer.parseInt(parts[1]), z = Integer.parseInt(parts[2]);
                assertTrue(axisVoxels.contains((15 - z) + "," + y + "," + x),
                        state + " voxel union not D4 r90 symmetric at " + v);
            }
        }
    }

    @Test
    void shipsScreenMixinRecipeLootTagLangAndGuide() throws IOException {
        JsonObject screen = readJson("assets/ae2/screens/ae2lpt_" + ID + ".json");
        JsonObject widgets = screen.getAsJsonObject("widgets");
        assertTrue(widgets.has("addChannel"));
        assertTrue(widgets.has("patternScroll"));
        assertTrue(widgets.has("hideMembers"));
        JsonObject mixins = readJson("ae2lightoptimizer.mixins.json");
        assertTrue(mixins.getAsJsonArray("mixins").toString().contains("BroadcastPatternProviderMixin"));
        assertTrue(mixins.getAsJsonArray("mixins").toString().contains("BroadcastUploadMixin"));
        JsonObject recipe = readJson("data/ae2lpt/recipe/" + ID + ".json");
        assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
        assertNotNull(resource("data/ae2lpt/loot_table/blocks/" + ID + ".json"));
        JsonObject pickaxe = readJson("data/minecraft/tags/block/mineable/pickaxe.json");
        assertTrue(pickaxe.getAsJsonArray("values").toString().contains("ae2lpt:" + ID));
        for (String lang : List.of("en_us.json", "zh_cn.json")) {
            JsonObject table = readJson("assets/ae2lpt/lang/" + lang);
            for (String key : LANG_KEYS) {
                assertTrue(table.has(key), lang + " missing " + key);
            }
        }
        for (String prefix : List.of("", "_zh_cn/")) {
            String guide = readText("assets/ae2lpt/ae2guide/" + prefix + "items-blocks-machines/" + ID + ".md");
            assertTrue(guide.contains("parent: ae2lpt:ae2lpt-index.md"));
            assertTrue(guide.contains("<BlockImage id=\"ae2lpt:" + ID + "\""));
            assertTrue(guide.contains("<RecipeFor id=\"ae2lpt:" + ID + "\" />"));
        }
    }

    private URL resource(String path) {
        return getClass().getClassLoader().getResource(path);
    }

    private String readText(String path) throws IOException {
        URL url = resource(path);
        assertNotNull(url, "Missing resource " + path);
        try (var in = url.openStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private JsonObject readJson(String path) throws IOException {
        return JsonParser.parseString(readText(path)).getAsJsonObject();
    }
}
