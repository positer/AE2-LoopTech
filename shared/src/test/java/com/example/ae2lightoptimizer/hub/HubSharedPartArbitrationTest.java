package com.example.ae2lightoptimizer.hub;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class HubSharedPartArbitrationTest {
    private static final String QUANTUM = "advanced_ae:quantum_computer";
    private static final String TIANSHU = "ae2lt:tianshu";
    private static final String MATRIX = "ae2lt:matter_matrix";

    @Test
    void cpuLeaseReturnsNullWhenNoClaimantsEligible() {
        assertNull(HubSharedPartArbitration.resolveCpuLeaseOwner(null, List.of()));
        assertNull(HubSharedPartArbitration.resolveCpuLeaseOwner(QUANTUM, List.of()));
    }

    @Test
    void cpuLeaseSelectsSoleEligibleClaimantEvenIfOpponentHasHigherPriority() {
        assertEquals(TIANSHU, HubSharedPartArbitration.resolveCpuLeaseOwner(
                null, List.of(new HubSharedPartArbitration.CpuClaimant(TIANSHU, false, 20))));
        assertEquals(QUANTUM, HubSharedPartArbitration.resolveCpuLeaseOwner(
                null, List.of(new HubSharedPartArbitration.CpuClaimant(QUANTUM, false, 10))));
    }

    @Test
    void cpuLeaseRetainsCurrentOwnerWhenBothEligibleForStability() {
        var both = List.of(
                new HubSharedPartArbitration.CpuClaimant(QUANTUM, false, 10),
                new HubSharedPartArbitration.CpuClaimant(TIANSHU, true, 20)
        );
        assertEquals(TIANSHU, HubSharedPartArbitration.resolveCpuLeaseOwner(TIANSHU, both));
        assertEquals(QUANTUM, HubSharedPartArbitration.resolveCpuLeaseOwner(QUANTUM, both));
    }

    @Test
    void cpuLeasePrefersSolePendingJobHolderOnColdBoot() {
        var tianshuPending = List.of(
                new HubSharedPartArbitration.CpuClaimant(QUANTUM, false, 10),
                new HubSharedPartArbitration.CpuClaimant(TIANSHU, true, 20)
        );
        assertEquals(TIANSHU, HubSharedPartArbitration.resolveCpuLeaseOwner(null, tianshuPending));

        var quantumPending = List.of(
                new HubSharedPartArbitration.CpuClaimant(QUANTUM, true, 10),
                new HubSharedPartArbitration.CpuClaimant(TIANSHU, false, 20)
        );
        assertEquals(QUANTUM, HubSharedPartArbitration.resolveCpuLeaseOwner(null, quantumPending));
    }

    @Test
    void cpuLeaseUsesDeterministicPriorityWhenNeitherOrBothHavePendingJobs() {
        var neitherPending = List.of(
                new HubSharedPartArbitration.CpuClaimant(TIANSHU, false, 20),
                new HubSharedPartArbitration.CpuClaimant(QUANTUM, false, 10)
        );
        assertEquals(QUANTUM, HubSharedPartArbitration.resolveCpuLeaseOwner(null, neitherPending));

        var bothPending = List.of(
                new HubSharedPartArbitration.CpuClaimant(TIANSHU, true, 20),
                new HubSharedPartArbitration.CpuClaimant(QUANTUM, true, 10)
        );
        assertEquals(QUANTUM, HubSharedPartArbitration.resolveCpuLeaseOwner(null, bothPending));
    }

    @Test
    void amplifierAllocationGrantsSoleValidClaimantAndIgnoresIneligibleOpponent() {
        var amps = List.of("amp_a");
        var onlyMatrix = HubSharedPartArbitration.allocateAmplifiers(
                amps, Map.of(), List.of(new HubSharedPartArbitration.AmplifierClaimant(MATRIX, 15, 20)));
        assertEquals(List.of("amp_a"), onlyMatrix.owned(MATRIX));
        assertTrue(onlyMatrix.owned(TIANSHU).isEmpty());
        assertTrue(onlyMatrix.unassigned().isEmpty());

        var baselineTianshuZeroMax = HubSharedPartArbitration.allocateAmplifiers(
                amps,
                Map.of(),
                List.of(
                        new HubSharedPartArbitration.AmplifierClaimant(TIANSHU, 0, 10),
                        new HubSharedPartArbitration.AmplifierClaimant(MATRIX, 15, 20)
                ));
        assertEquals(List.of("amp_a"), baselineTianshuZeroMax.owned(MATRIX));
        assertTrue(baselineTianshuZeroMax.owned(TIANSHU).isEmpty());
        assertTrue(baselineTianshuZeroMax.unassigned().isEmpty());
    }

    @Test
    void amplifierAllocationAssignsAtMostOneOwnerAndPreservesExistingValidOwner() {
        var amps = List.of("amp_a");
        var preservedMatrix = HubSharedPartArbitration.allocateAmplifiers(
                amps,
                Map.of("amp_a", MATRIX),
                List.of(
                        new HubSharedPartArbitration.AmplifierClaimant(TIANSHU, 15, 10),
                        new HubSharedPartArbitration.AmplifierClaimant(MATRIX, 15, 20)
                ));
        assertEquals(List.of("amp_a"), preservedMatrix.owned(MATRIX));
        assertTrue(preservedMatrix.owned(TIANSHU).isEmpty());
        assertTrue(preservedMatrix.unassigned().isEmpty());

        // After matrix loses eligibility, Tianshu takes over cleanly
        var fallbackTianshu = HubSharedPartArbitration.allocateAmplifiers(
                amps,
                Map.of("amp_a", MATRIX),
                List.of(new HubSharedPartArbitration.AmplifierClaimant(TIANSHU, 15, 10)));
        assertEquals(List.of("amp_a"), fallbackTianshu.owned(TIANSHU));
        assertTrue(fallbackTianshu.owned(MATRIX).isEmpty());
    }

    @Test
    void amplifierAllocationSpillsOverflowDeterministicallyAndPreservesNativeRejectionViaUnassigned() {
        var stableMatrixOnly = HubSharedPartArbitration.allocateAmplifiers(
                List.of("amp_1"),
                Map.of(),
                List.of(new HubSharedPartArbitration.AmplifierClaimant(MATRIX, 0, 20)));
        assertTrue(stableMatrixOnly.owned(MATRIX).isEmpty());
        assertEquals(List.of("amp_1"), stableMatrixOnly.unassigned());

        var sixteenAmps = java.util.stream.IntStream.rangeClosed(1, 16)
                .mapToObj(i -> String.format("amp_%02d", i))
                .toList();
        var splitSixteen = HubSharedPartArbitration.allocateAmplifiers(
                sixteenAmps,
                Map.of(),
                List.of(
                        new HubSharedPartArbitration.AmplifierClaimant(TIANSHU, 15, 10),
                        new HubSharedPartArbitration.AmplifierClaimant(MATRIX, 15, 20)
                ));
        assertEquals(15, splitSixteen.owned(TIANSHU).size());
        assertEquals(List.of("amp_16"), splitSixteen.owned(MATRIX));
        assertTrue(splitSixteen.unassigned().isEmpty());
    }
}
