package com.example.ae2lightoptimizer.hub;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure arbitration rules for shared physical parts inside a single Integration Hub:
 * 1) Exclusive external CPU ownership of shared vanilla-path CPU blocks.
 * 2) Per-position exclusive amplifier ownership between Lightning's Tianshu CPU
 *    and Matter Warping Matrix.
 */
public final class HubSharedPartArbitration {
    public record CpuEligibility(boolean eligible, boolean hasPendingJobs) {
        public static CpuEligibility ineligible() {
            return new CpuEligibility(false, false);
        }

        public static CpuEligibility eligible(boolean hasPendingJobs) {
            return new CpuEligibility(true, hasPendingJobs);
        }
    }

    public record CpuClaimant(String ownerId, boolean hasPendingJobs, int priority) {
        public CpuClaimant {
            Objects.requireNonNull(ownerId, "ownerId");
        }
    }

    public record AmplifierClaimant(String ownerId, int maxAmplifiers, int priority) {
        public AmplifierClaimant {
            Objects.requireNonNull(ownerId, "ownerId");
        }
    }

    public record AmplifierAllocation<P>(Map<String, List<P>> ownedByOwner, List<P> unassigned) {
        public List<P> owned(String ownerId) {
            List<P> list = ownedByOwner.get(ownerId);
            return list == null ? List.of() : list;
        }
    }

    private HubSharedPartArbitration() {}

    /**
     * Resolves the single owner allowed to lease a hub's shared vanilla-path CPU blocks.
     * - No eligible claimants -> null.
     * - One eligible claimant -> that claimant.
     * - Multiple eligible claimants:
     *   1) Keep {@code currentOwner} if still eligible (stability against churn).
     *   2) Otherwise if exactly one claimant holds pending checkpoint/saved jobs, prefer it.
     *   3) Otherwise select deterministically by lowest (priority, ownerId).
     */
    public static String resolveCpuLeaseOwner(String currentOwner, List<CpuClaimant> eligibleClaimants) {
        if (eligibleClaimants == null || eligibleClaimants.isEmpty()) {
            return null;
        }
        if (eligibleClaimants.size() == 1) {
            return eligibleClaimants.get(0).ownerId();
        }
        if (currentOwner != null) {
            for (CpuClaimant claimant : eligibleClaimants) {
                if (currentOwner.equals(claimant.ownerId())) {
                    return currentOwner;
                }
            }
        }
        List<CpuClaimant> pending = new ArrayList<>();
        for (CpuClaimant claimant : eligibleClaimants) {
            if (claimant.hasPendingJobs()) {
                pending.add(claimant);
            }
        }
        if (pending.size() == 1) {
            return pending.get(0).ownerId();
        }
        return eligibleClaimants.stream()
                .min(Comparator.comparingInt(CpuClaimant::priority).thenComparing(CpuClaimant::ownerId))
                .map(CpuClaimant::ownerId)
                .orElse(null);
    }

    /**
     * Assigns each physical amplifier position to at most one eligible claimant up to its
     * native amplifier capacity, preserving valid existing owners before allocating remaining
     * amplifiers deterministically by (priority, ownerId). Any excess or rejected-tier
     * amplifiers are returned in {@code unassigned} so each native rule set can inspect them.
     */
    public static <P> AmplifierAllocation<P> allocateAmplifiers(
            List<P> sortedAmplifiers,
            Map<P, String> existingOwners,
            List<AmplifierClaimant> eligibleClaimants) {
        Objects.requireNonNull(sortedAmplifiers, "sortedAmplifiers");
        Map<String, AmplifierClaimant> activeByOwner = new LinkedHashMap<>();
        List<AmplifierClaimant> ordered = new ArrayList<>();
        if (eligibleClaimants != null) {
            for (AmplifierClaimant claimant : eligibleClaimants) {
                if (claimant != null && claimant.maxAmplifiers() > 0 && !activeByOwner.containsKey(claimant.ownerId())) {
                    activeByOwner.put(claimant.ownerId(), claimant);
                    ordered.add(claimant);
                }
            }
        }
        ordered.sort(Comparator.comparingInt(AmplifierClaimant::priority).thenComparing(AmplifierClaimant::ownerId));

        Map<String, List<P>> owned = new LinkedHashMap<>();
        for (AmplifierClaimant claimant : ordered) {
            owned.put(claimant.ownerId(), new ArrayList<>());
        }

        List<P> remaining = new ArrayList<>();
        for (P pos : sortedAmplifiers) {
            String previousOwner = existingOwners == null ? null : existingOwners.get(pos);
            AmplifierClaimant previous = previousOwner == null ? null : activeByOwner.get(previousOwner);
            if (previous != null) {
                List<P> list = owned.get(previous.ownerId());
                if (list.size() < previous.maxAmplifiers()) {
                    list.add(pos);
                    continue;
                }
            }
            remaining.add(pos);
        }

        List<P> unassigned = new ArrayList<>();
        for (P pos : remaining) {
            AmplifierClaimant chosen = null;
            for (AmplifierClaimant claimant : ordered) {
                if (owned.get(claimant.ownerId()).size() < claimant.maxAmplifiers()) {
                    chosen = claimant;
                    break;
                }
            }
            if (chosen != null) {
                owned.get(chosen.ownerId()).add(pos);
            } else {
                unassigned.add(pos);
            }
        }

        Map<String, List<P>> immutableOwned = new LinkedHashMap<>();
        for (Map.Entry<String, List<P>> entry : owned.entrySet()) {
            immutableOwned.put(entry.getKey(), Collections.unmodifiableList(entry.getValue()));
        }
        return new AmplifierAllocation<>(
                Collections.unmodifiableMap(immutableOwned),
                Collections.unmodifiableList(unassigned));
    }
}
