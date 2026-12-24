package com.example.ae2lightoptimizer.factory;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Guards the 1.21.1 native count/route parity for compound machine tags (A&B). */
class FactoryJobCompoundTagsContractTest {
    @Test
    void compoundMachineTagsDeduplicateCountsAndResolveGenericTargets() throws Exception {
        String job = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/factory/FactoryJob.java"));
        assertTrue(job.contains("return countMachineTags(host.tags.names().stream().filter(FactoryJob::machineTag).toList(), resource);"));
        assertTrue(job.contains("if (FactoryTags.compound(tag)) return countMachineTags(FactoryTags.expression(tag), resource);"));
        assertTrue(job.contains("private long countMachineTags(List<String> tags, String resource) {"));
        assertTrue(job.contains("positions.addAll(machinePositions(name));"));
        assertTrue(job.contains("return Math.addExact(extra, FactoryNativeTransfers.count((ServerLevel)host.getLevel(),List.copyOf(positions),nativeFilter(resource)));"));
        assertTrue(job.contains("if (FactoryTags.compound(tag)) {"));
        assertTrue(job.contains("for (String part : FactoryTags.expression(tag)) for (var target : targets(part, face, get)) {"));
        assertTrue(job.contains("if (seen.add(key)) all.add(target);"));
        assertFalse(job.contains("long total = 0;\n            for (String name : host.tags.names()) {"));
    }
}
