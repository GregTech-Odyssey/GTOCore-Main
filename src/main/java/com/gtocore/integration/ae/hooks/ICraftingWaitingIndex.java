package com.gtocore.integration.ae.hooks;

import appeng.api.stacks.AEKey;
import appeng.me.cluster.implementations.CraftingCPUCluster;

public interface ICraftingWaitingIndex {

    void gto$addWaiting(AEKey what, CraftingCPUCluster cpu);

    void gto$removeWaiting(AEKey what, CraftingCPUCluster cpu);

    void gto$rebuildWaitingIndex();
}
