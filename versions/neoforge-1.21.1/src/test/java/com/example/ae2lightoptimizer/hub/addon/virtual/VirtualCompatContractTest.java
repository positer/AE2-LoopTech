package com.example.ae2lightoptimizer.hub.addon.virtual;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class VirtualCompatContractTest {
    private static final List<String> VIRTUAL_MIXINS = List.of(
            "virtual.VeFootprintMixin",
            "virtual.VeValidationMixin",
            "virtual.VeStellarMixin",
            "virtual.VeStellarBuilderMixin",
            "virtual.VeCelestialMixin",
            "virtual.VeStrippingMixin",
            "virtual.VeStellarOwnerMixin",
            "virtual.VeCelestialOwnerMixin");

    @Test
    void registersAllVirtualMixinsWithoutAnonymousInnerClassesOrRetiredChamberTarget() throws Exception {
        Set<String> registered = new HashSet<>();
        try (var in = VirtualCompatContractTest.class.getResourceAsStream("/ae2lightoptimizer.mixins.json")) {
            assertNotNull(in, "ae2lightoptimizer.mixins.json missing");
            var root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            root.getAsJsonArray("mixins").forEach(e -> registered.add(e.getAsString()));
        }

        for (String name : VIRTUAL_MIXINS) {
            assertTrue(registered.contains(name), "Missing mixin registration: " + name);
            String path = "/com/example/ae2lightoptimizer/mixin/" + name.replace('.', '/') + ".class";
            assertNotNull(VirtualCompatContractTest.class.getResource(path), "Missing compiled mixin class: " + name);
            String inner = path.substring(0, path.length() - 6) + "$1.class";
            assertNull(VirtualCompatContractTest.class.getResource(inner), "Anonymous inner class is forbidden inside Mixin: " + name);
        }

        String pluginSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/compat/OptionalCompatMixinPlugin.java"));
        assertTrue(pluginSrc.contains("\"dev.ae2virtualexecutor.\""));

        String ownerMixinSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/mixin/virtual/VeStellarOwnerMixin.java"));
        assertFalse(ownerMixinSrc.contains("MachineChamberEntity"));

        String apiSrc = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/hub/addon/virtual/VirtualApi.java"));
        assertFalse(apiSrc.contains("MachineChamberEntity"));
        assertFalse(apiSrc.contains("machineChambers"));
        assertFalse(apiSrc.contains("stripFormed.getBoolean"));
        assertFalse(apiSrc.contains("webFormed.getBoolean(be)"));
    }
}
