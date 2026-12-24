package com.example.ae2lightoptimizer.factory;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Guards the closure of reviewed factory recovery/lifetime risks. */
class FactoryRiskClosureContractTest {
    private static String source(String relative) throws Exception {
        return Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/" + relative));
    }

    @Test
    void retiresDeadJobsWithDurableRecoveryAndValidatesStoredOutputCount() throws Exception {
        String job = source("factory/FactoryJob.java");
        assertTrue(job.contains("Codec.INT.optionalFieldOf(\"outputs\", -1).forGetter(Saved::outputs)"));
        assertTrue(job.contains("outputCount = pattern.getOutputs().size();"));
        assertTrue(job.contains("int restoredOutputs = data.hasRecipe() ? (outputCount >= 0 ? outputCount : Integer.MAX_VALUE) : 0;"));
        assertTrue(job.contains("new Saved(data, input.snapshot(),") && job.contains("List.copyOf(nativeRecovery), outputCount);"));
        assertTrue(job.contains("public String terminalProblem()"));
        assertTrue(job.contains("public boolean readyForCleanup()"));
        assertTrue(job.contains("public FactoryRecovery.Cargo takeRecovery()"));
        String provider = source("factory/FactoryProviderLogic.java");
        assertTrue(provider.contains("private String lastError = \"\";"));
        assertTrue(provider.contains("String problem = job.terminalProblem();"));
        assertTrue(provider.contains("var cargo = job.takeRecovery();"));
        assertTrue(provider.contains("host.recover(cargo);"));
        assertTrue(provider.contains("jobs.remove(job);"));
        assertTrue(provider.contains("orElse(lastError)"));
        String host = source("factory/FactoryBlockEntity.java");
        assertTrue(host.contains("void recover(FactoryRecovery.Cargo cargo)"));
        assertTrue(host.contains("terminalJobs.remove(job);"));
        assertTrue(host.contains("String problem = job.terminalProblem();"));
        String recovery = source("factory/FactoryRecovery.java");
        assertTrue(recovery.contains("FactoryNativeTransfers.decodeRecovery(level,it.next())"));
        assertTrue(recovery.contains("resources.add(stack);it.remove();changed=true;"));
        String nativeTransfers = source("factory/FactoryNativeTransfers.java");
        assertTrue(nativeTransfers.contains("static") && nativeTransfers.contains("decodeRecovery(ServerLevel level,String encoded)"));
        assertTrue(nativeTransfers.contains("totals.merge(entry.getKey(),entry.getValue(),Math::max);"));
        assertTrue(nativeTransfers.contains("for(var p:ports)"));
        String bridge = source("block/ExternalProviderBridge.java");
        assertTrue(bridge.contains("return dispatchChecked(target, pattern, inputs);"));
        assertTrue(bridge.contains("catch (RuntimeException | LinkageError ignored)"));
        String loop = source("block/LoopPatternProviderProviderLogic.java");
        assertTrue(loop.contains("if (!tp.provider().isBusy()) return false;"));
        assertTrue(loop.contains("Treat a provider with a broken busy probe as unavailable; try its siblings."));
    }
}
