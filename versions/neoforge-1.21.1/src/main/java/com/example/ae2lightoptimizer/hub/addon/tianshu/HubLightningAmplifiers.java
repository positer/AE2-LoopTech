package com.example.ae2lightoptimizer.hub.addon.tianshu;

import com.example.ae2lightoptimizer.hub.HubSharedPartArbitration;
import com.example.ae2lightoptimizer.hub.HubStructure;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Coordinates exclusive ownership of shared {@code ae2lt:tianshu_amplifier_unit}
 * blocks between Lightning's Tianshu supercomputer CPU and Matter Warping Matrix
 * inside the same Integration Hub.
 */
public final class HubLightningAmplifiers {
    public interface ClaimantProvider {
        String owner();
        int priority();
        boolean isAmplifier(ServerLevel level, BlockPos pos);
        OptionalInt assessMaxAmplifiers(ServerLevel level, HubStructure hub);
    }

    private static final List<ClaimantProvider> providers = new ArrayList<>();
    private static final Map<HubStructure, Map<BlockPos, String>> claimedByHub = new IdentityHashMap<>();

    private HubLightningAmplifiers() {}

    public static void register(ClaimantProvider provider) {
        for (int i = 0; i < providers.size(); i++) {
            if (providers.get(i).owner().equals(provider.owner())) {
                providers.set(i, provider);
                return;
            }
        }
        providers.add(provider);
    }

    public static String ownerOf(HubStructure hub, BlockPos pos) {
        var map = claimedByHub.get(hub);
        return map == null ? null : map.get(pos);
    }

    public static void recordClaim(HubStructure hub, String owner, Collection<BlockPos> owned) {
        var map = claimedByHub.get(hub);
        if (map != null) {
            map.values().removeIf(owner::equals);
            if (map.isEmpty() && (owned == null || owned.isEmpty())) {
                claimedByHub.remove(hub);
                return;
            }
        }
        if (owned == null || owned.isEmpty()) {
            return;
        }
        var target = claimedByHub.computeIfAbsent(hub, k -> new HashMap<>());
        for (var pos : owned) {
            target.put(pos.immutable(), owner);
        }
    }

    public static void releaseClaim(HubStructure hub, String owner) {
        var map = claimedByHub.get(hub);
        if (map == null) return;
        map.values().removeIf(owner::equals);
        if (map.isEmpty()) {
            claimedByHub.remove(hub);
        }
    }

    public static HubSharedPartArbitration.AmplifierAllocation<BlockPos> resolve(
            ServerLevel level, HubStructure hub) {
        var amps = new ArrayList<BlockPos>();
        for (var pos : hub.members()) {
            if (!level.hasChunkAt(pos)) continue;
            for (var provider : providers) {
                if (provider.isAmplifier(level, pos)) {
                    amps.add(pos.immutable());
                    break;
                }
            }
        }
        if (amps.isEmpty()) {
            return new HubSharedPartArbitration.AmplifierAllocation<>(Map.of(), List.of());
        }
        amps.sort(BlockPos::compareTo);
        var claimants = new ArrayList<HubSharedPartArbitration.AmplifierClaimant>();
        for (var provider : providers) {
            var max = provider.assessMaxAmplifiers(level, hub);
            if (max.isPresent()) {
                claimants.add(new HubSharedPartArbitration.AmplifierClaimant(
                        provider.owner(), max.getAsInt(), provider.priority()));
            }
        }
        return HubSharedPartArbitration.allocateAmplifiers(amps, claimedByHub.get(hub), claimants);
    }
}
