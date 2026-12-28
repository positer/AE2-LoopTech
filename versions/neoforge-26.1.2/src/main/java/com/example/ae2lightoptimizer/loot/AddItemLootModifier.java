package com.example.ae2lightoptimizer.loot;

import com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig;
import com.example.ae2lightoptimizer.item.ModItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Appends an item drop via NeoForge 26.1.2 GLM without replacing the target block's loot table.
 * When {@code skipIfSelfDropped} is enabled, any Silk Touch or custom self-drop suppresses the bonus.
 */
public final class AddItemLootModifier extends LootModifier {
    public static final MapCodec<AddItemLootModifier> CODEC = RecordCodecBuilder.mapCodec(inst ->
            codecStart(inst).and(inst.group(
                    BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(m -> m.item),
                    Codec.INT.optionalFieldOf("count", 1).forGetter(m -> m.count),
                    Codec.BOOL.optionalFieldOf("skip_if_self_dropped", true).forGetter(m -> m.skipIfSelfDropped)
            )).apply(inst, AddItemLootModifier::new));

    private final Item item;
    private final int count;
    private final boolean skipIfSelfDropped;

    public AddItemLootModifier(LootItemCondition[] conditions, int priority, Item item, int count,
            boolean skipIfSelfDropped) {
        super(conditions, priority);
        this.item = item;
        this.count = count;
        this.skipIfSelfDropped = skipIfSelfDropped;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        int effectiveCount = count;
        if (item == ModItems.LOOP_CRYSTAL.get()) {
            var cfg = LoopTechRuntimeConfig.loot();
            if (!cfg.mysteriousCubeLoopCrystalEnabled()) return generatedLoot;
            effectiveCount = cfg.mysteriousCubeLoopCrystalCount();
        }
        if (effectiveCount <= 0) return generatedLoot;
        if (skipIfSelfDropped) {
            var state = context.getOptionalParameter(LootContextParams.BLOCK_STATE);
            if (state != null) {
                Item selfItem = state.getBlock().asItem();
                if (selfItem != Items.AIR) {
                    for (var stack : generatedLoot) {
                        if (stack.is(selfItem)) return generatedLoot;
                    }
                }
            }
        }
        generatedLoot.add(new ItemStack(item, effectiveCount));
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
