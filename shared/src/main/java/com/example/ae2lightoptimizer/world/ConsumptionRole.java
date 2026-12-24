package com.example.ae2lightoptimizer.world;

/**
 * 世界合成模拟器的三类投入角色，同时适用于物品槽与流体槽：
 * <ul>
 *   <li>{@link #RAW_MATERIAL}（原材料）：按批整倍率消耗，总消耗 = 每批用量 × 批次数。</li>
 *   <li>{@link #FUEL}（燃料）：每次结算只扣一次固定用量，不随批次数倍增（例如每轮 1 个凝胶食物、每轮 1,000 mB 水）。</li>
 *   <li>{@link #CATALYST}（催化剂）：只要求槽内存在足量催化剂，不消耗。</li>
 * </ul>
 */
public enum ConsumptionRole {
    RAW_MATERIAL("原材料", true, true),
    FUEL("燃料", true, false),
    CATALYST("催化剂", false, false);

    private final String label;
    private final boolean consumed;
    private final boolean perBatchMultiplier;

    ConsumptionRole(String label, boolean consumed, boolean perBatchMultiplier) {
        this.label = label;
        this.consumed = consumed;
        this.perBatchMultiplier = perBatchMultiplier;
    }

    public String label() { return label; }
    public boolean consumed() { return consumed; }
    public boolean perBatchMultiplier() { return perBatchMultiplier; }

    /**
     * 一次结算实际消耗的数量。原材料按批次数倍增；燃料固定只消耗一次；催化剂不消耗。
     */
    public long consumedAmount(long amount, int batches) {
        if (batches <= 0) return 0L;
        return switch (this) {
            case RAW_MATERIAL -> amount * batches;
            case FUEL -> amount;
            case CATALYST -> 0L;
        };
    }
}
