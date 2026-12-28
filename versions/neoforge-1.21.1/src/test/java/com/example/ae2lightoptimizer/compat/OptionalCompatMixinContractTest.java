package com.example.ae2lightoptimizer.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.ae2lightoptimizer.hub.ui.HubMemberLease;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class OptionalCompatMixinContractTest {
    private static final List<String> OPTIONAL_NAMESPACES = List.of(
            "dev.ae2virtualexecutor.", "com.appliedmoremachines.", "com.extendedae_plus.",
            "com.moakiee.", "com.lumina.", "com.glodblock.", "com.lowdragmc.", "com.sorrowmist.",
            "com.fish_dan_.", "com.atir.", "net.pedroksl.", "cn.dancingsnow.", "io.github.lounode.",
            "cn.furina.", "guideme.");
    private static final Pattern INJECTOR = Pattern.compile(
            "@(Inject|Redirect|WrapOperation|WrapMethod|ModifyVariable|ModifyArg|ModifyArgs|ModifyExpressionValue|ModifyConstant)\\s*\\(");
    private static final Pattern MIXIN_ANNOTATION = Pattern.compile("@Mixin\\s*\\(");
    private static final Pattern QUOTED = Pattern.compile("\"([^\"]+)\"");
    private static final Pattern REQUIRE = Pattern.compile("\\brequire\\s*=");

    @Test
    void allMixinConfigsWithOptionalTargetsDeclarePlugin() throws IOException {
        Path resources = Path.of("src/main/resources");
        Path javaRoot = Path.of("src/main/java");
        try (Stream<Path> files = Files.list(resources)) {
            List<Path> configs = files
                    .filter(p -> p.getFileName().toString().endsWith("mixins.json"))
                    .toList();
            assertFalse(configs.isEmpty(), "expected mixin config files");
            for (Path configPath : configs) {
                JsonObject json = JsonParser.parseString(Files.readString(configPath, StandardCharsets.UTF_8)).getAsJsonObject();
                String pkg = json.get("package").getAsString().replace('.', '/');
                boolean hasOptional = false;
                for (String section : List.of("mixins", "client", "server")) {
                    if (!json.has(section)) continue;
                    for (JsonElement entry : json.getAsJsonArray(section)) {
                        Path src = javaRoot.resolve(pkg).resolve(entry.getAsString().replace('.', '/') + ".java");
                        if (!Files.exists(src)) continue;
                        if (isOptionalPseudo(Files.readString(src, StandardCharsets.UTF_8))) {
                            hasOptional = true;
                            break;
                        }
                    }
                }
                if (hasOptional) {
                    assertTrue(json.has("plugin"), configPath.getFileName() + " must declare OptionalCompatMixinPlugin");
                    assertEquals("com.example.ae2lightoptimizer.compat.OptionalCompatMixinPlugin",
                            json.get("plugin").getAsString(),
                            configPath.getFileName() + " plugin mismatch");
                }
            }
        }
    }

    @Test
    void pluginCoversRequiredOptionalNamespaces() throws IOException {
        String plugin = Files.readString(
                Path.of("src/main/java/com/example/ae2lightoptimizer/compat/OptionalCompatMixinPlugin.java"),
                StandardCharsets.UTF_8);
        assertTrue(plugin.contains("\"cn.furina.\""), "must guard cn.furina.");
        assertTrue(plugin.contains("\"com.moakiee.\""), "must guard com.moakiee.");
        assertTrue(plugin.contains("\"cn.dancingsnow.\""), "must guard cn.dancingsnow.");
        assertTrue(plugin.contains("\"com.appliedmoremachines.\""), "must guard com.appliedmoremachines.");
        assertTrue(plugin.contains("\"com.lowdragmc.\""), "must guard com.lowdragmc.");
        assertTrue(plugin.contains("\"com.lumina.\""), "must guard com.lumina.");
        assertTrue(plugin.contains("present(targetClassName)"), "must check target class presence");
    }

    @Test
    void optionalPseudoMixinsSpecifyRequireZeroAndRemoveUnsafeThreadLocals() throws IOException {
        Path javaRoot = Path.of("src/main/java");
        List<String> failures = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(javaRoot)) {
            for (Path src : walk.filter(p -> p.getFileName().toString().endsWith("Mixin.java")).toList()) {
                String text = Files.readString(src, StandardCharsets.UTF_8);
                if (!isOptionalPseudo(text)) continue;
                Matcher m = INJECTOR.matcher(text);
                while (m.find()) {
                    int end = matchingParen(text, m.end() - 1);
                    String body = text.substring(m.end(), end);
                    if (!REQUIRE.matcher(body).find()) {
                        int line = text.substring(0, m.start()).split("\n", -1).length;
                        failures.add(javaRoot.relativize(src) + ":" + line + " @" + m.group(1) + " missing require");
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), "Optional @Pseudo mixins missing require=0: " + failures);

        for (String name : List.of(
                "com/example/ae2lightoptimizer/mixin/ae2mm/Ae2mmBroadcastMysticMixin.java",
                "com/example/ae2lightoptimizer/mixin/ae2mm/Ae2mmHubFactoryProcessorMixin.java",
                "com/example/ae2lightoptimizer/mixin/ae2mm/Ae2mmHubReactorProcessorMixin.java")) {
            String src = Files.readString(javaRoot.resolve(name), StandardCharsets.UTF_8);
            assertFalse(src.contains("ThreadLocal"), name + " must not use ThreadLocal across injectors");
            if (!name.endsWith("Ae2mmBroadcastMysticMixin.java")) {
                assertFalse(src.contains("@Local"), name + " must not use @Local with @Coerce");
                assertTrue(src.contains("borrowedPatternForProcessor(this, key)"),
                        name + " must match processor identity directly");
            }
        }

        String ldlib = Files.readString(
                javaRoot.resolve("com/example/ae2lightoptimizer/mixin/HubLdlibBlockUiLeaseMixin.java"),
                StandardCharsets.UTF_8);
        assertTrue(ldlib.contains("@WrapOperation"), "HubLdlibBlockUiLeaseMixin must wrap stillValid");
        assertTrue(ldlib.contains("finally"), "HubLdlibBlockUiLeaseMixin must release lease in finally");

        String furnace = Files.readString(
                javaRoot.resolve("com/example/ae2lightoptimizer/hub/addon/useless/HubUselessFurnace.java"),
                StandardCharsets.UTF_8);
        assertTrue(furnace.contains("IN_NATIVE_CHECK.remove();"), "HubUselessFurnace must remove IN_NATIVE_CHECK");
    }

    @Test
    void hubMemberLeaseDepthReturnsToZeroAfterException() {
        assertFalse(HubMemberLease.isWithinStillValid());
        try {
            HubMemberLease.beginStillValid();
            assertTrue(HubMemberLease.isWithinStillValid());
            throw new IllegalStateException("simulated failure");
        } catch (IllegalStateException expected) {
            // expected
        } finally {
            HubMemberLease.endStillValid();
        }
        assertFalse(HubMemberLease.isWithinStillValid());
    }

    private static boolean isOptionalPseudo(String text) {
        if (!text.contains("@Pseudo")) return false;
        Matcher m = MIXIN_ANNOTATION.matcher(text);
        if (!m.find()) return false;
        int end = matchingParen(text, m.end() - 1);
        if (end < 0) return false;
        String body = text.substring(m.start(), end + 1);
        Matcher q = QUOTED.matcher(body);
        boolean any = false;
        while (q.find()) {
            any = true;
            String target = q.group(1);
            if (OPTIONAL_NAMESPACES.stream().noneMatch(target::startsWith)) return false;
        }
        return any;
    }

    private static int matchingParen(String s, int openIdx) {
        int depth = 0;
        boolean inStr = false;
        boolean esc = false;
        for (int i = openIdx; i < s.length(); i++) {
            char c = s.charAt(i);
            if (esc) {
                esc = false;
                continue;
            }
            if (c == '\\' && inStr) {
                esc = true;
                continue;
            }
            if (c == '"') {
                inStr = !inStr;
                continue;
            }
            if (!inStr) {
                if (c == '(') depth++;
                else if (c == ')') {
                    depth--;
                    if (depth == 0) return i;
                }
            }
        }
        return -1;
    }
}
