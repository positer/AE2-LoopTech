package com.example.ae2lightoptimizer.storage;

import appeng.api.stacks.GenericStack;
import com.example.ae2lightoptimizer.factory.FactoryPatternData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.math.BigInteger;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Only the part above AE2's visible long is stored here. Keep the complete key, including components. */
public record CellExcess(GenericStack identity, String digits) {
    static final BigInteger WINDOW = BigInteger.valueOf(Long.MAX_VALUE);
    static final BigInteger LIMIT = com.example.ae2lightoptimizer.crafting.BulkQuantity.MAX;
    private static final Codec<List<CellExcess>> ENTRIES = RecordCodecBuilder.<CellExcess>create(i -> i.group(
            GenericStack.CODEC.fieldOf("key").forGetter(CellExcess::identity),
            Codec.string(1, 64).validate(s -> s.matches("[1-9][0-9]*")
                    ? com.mojang.serialization.DataResult.success(s)
                    : com.mojang.serialization.DataResult.error(() -> "Invalid excess"))
                    .fieldOf("extra").forGetter(CellExcess::digits)
    ).apply(i, CellExcess::new)).listOf();

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<CellExcess>>> TYPE =
            FactoryPatternData.COMPONENTS.registerComponentType("cell_excess", b -> b.persistent(ENTRIES)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(ENTRIES)));

    public static void bootstrap() {}
}
