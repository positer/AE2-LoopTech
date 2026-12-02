package com.example.ae2lightoptimizer.hub.quantum;

import appeng.blockentity.qnb.QuantumBridgeBlockEntity;

/** Exact geometry binding into the existing AE2 cluster, with no synthetic ring block entities. */
public interface HubNativeQuantumAttachment {
    boolean ae2lpt$isLoneHubQuantumCluster();

    void ae2lpt$bindLoneQuantumCenter(QuantumBridgeBlockEntity chamber);
}
