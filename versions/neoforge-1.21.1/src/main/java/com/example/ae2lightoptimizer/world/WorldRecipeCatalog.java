package com.example.ae2lightoptimizer.world;

import appeng.blockentity.qnb.QuantumBridgeBlockEntity;
import appeng.core.definitions.AEItems;
import appeng.recipes.transform.TransformRecipe;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.TreeMap;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;

public final class WorldRecipeCatalog {
    private static final Logger LOG = LogUtils.getLogger();
    private record Cached(long configRevision, Object recipeManager, List<Entry> entries) {}
    private static final Map<MinecraftServer, Cached> CACHE = new WeakHashMap<>();
    private static final TagKey<Item> EXPLOSIVES =
            TagKey.create(Registries.ITEM, ResourceLocation.parse("ae2lpt:world_simulator_explosives"));
    private static final int MAX_INPUT_ITEMS = 9 * 99 * 16;

    /** 物品槽投入：原材料按批整倍率消耗，燃料每轮只扣一次固定量，催化剂只要求存在且不消耗。 */
    record Requirement(Predicate<ItemStack> matches, ConsumptionRole role, int count, boolean catalystPerBatch) {
        Requirement(Predicate<ItemStack> matches, ConsumptionRole role, int count) {
            this(matches, role, count, false);
        }
        Requirement(Predicate<ItemStack> matches, ConsumptionRole role) {
            this(matches, role, 1, false);
        }
        static Requirement raw(Predicate<ItemStack> matches, int count) {
            return new Requirement(matches, ConsumptionRole.RAW_MATERIAL, count);
        }
        static Requirement fuel(Predicate<ItemStack> matches, int count) {
            return new Requirement(matches, ConsumptionRole.FUEL, count);
        }
        static Requirement catalyst(Predicate<ItemStack> matches, int count) {
            return new Requirement(matches, ConsumptionRole.CATALYST, count);
        }
        static Requirement catalystPerBatch(Predicate<ItemStack> matches, int count) {
            return new Requirement(matches, ConsumptionRole.CATALYST, count, true);
        }
    }

    /** 流体槽投入：与物品槽共用同一组三类角色（原材料/燃料/催化剂）。 */
    record FluidInput(Predicate<Fluid> matches, int amount, ConsumptionRole role) {
        FluidInput {
            if (amount <= 0) throw new IllegalArgumentException("fluid amount must be positive");
        }
        int consumedFor(int batches) {
            return (int) Math.min(Integer.MAX_VALUE, role.consumedAmount(amount, batches));
        }
        static FluidInput raw(Predicate<Fluid> matches, int amount) {
            return new FluidInput(matches, amount, ConsumptionRole.RAW_MATERIAL);
        }
        static FluidInput fuel(Predicate<Fluid> matches, int amount) {
            return new FluidInput(matches, amount, ConsumptionRole.FUEL);
        }
        static FluidInput catalyst(Predicate<Fluid> matches, int amount) {
            return new FluidInput(matches, amount, ConsumptionRole.CATALYST);
        }
    }

    enum OutputTiming { PER_BATCH, PER_SETTLEMENT }

    record FluidOutput(Fluid fluid, boolean returnInput, int amount, OutputTiming timing) {
        FluidOutput {
            if (amount <= 0 || (!returnInput && fluid == null)) {
                throw new IllegalArgumentException("fluid output must specify a positive amount and fluid");
            }
        }
        static FluidOutput perBatch(Fluid fluid, int amount) {
            return new FluidOutput(fluid, false, amount, OutputTiming.PER_BATCH);
        }
        static FluidOutput perSettlement(Fluid fluid, int amount) {
            return new FluidOutput(fluid, false, amount, OutputTiming.PER_SETTLEMENT);
        }
        static FluidOutput returnInputPerBatch(int amount) {
            return new FluidOutput(null, true, amount, OutputTiming.PER_BATCH);
        }
        static FluidOutput returnInputPerSettlement(int amount) {
            return new FluidOutput(null, true, amount, OutputTiming.PER_SETTLEMENT);
        }
        Fluid resolve(Fluid incoming) {
            return returnInput ? incoming : fluid;
        }
        int totalAmount(int batches) {
            long total = (long) amount * (timing == OutputTiming.PER_BATCH ? batches : 1);
            return (int) Math.min(Integer.MAX_VALUE, total);
        }
    }

    record Plan(Entry recipe, BatchAllocation.Result items, FluidStack fluidOutput) {}

    record Entry(ResourceLocation id, int priority, List<Requirement> requirements,
                 FluidInput fluidInput, FluidOutput fluidOutput,
                 ItemStack result, Consumer<ItemStack> prepareResult, boolean crystalGrowth) {
        Entry(ResourceLocation id, int priority, List<Requirement> requirements,
              FluidInput fluidInput, FluidOutput fluidOutput,
              ItemStack result, Consumer<ItemStack> prepareResult) {
            this(id, priority, requirements, fluidInput, fluidOutput, result, prepareResult, false);
        }
        int totalRequired() {
            int total = 0;
            for (var requirement : requirements) {
                total = Math.min(MAX_INPUT_ITEMS + 1, total + requirement.count);
            }
            return total;
        }

        Plan plan(ItemStack[] inputs, ItemStack output, FluidStack incoming, FluidStack outgoing, int multiplier, boolean direct) {
            int limit = MAX_INPUT_ITEMS;
            if (!direct && !result.isEmpty()) {
                if (!output.isEmpty() && (prepareResult != null || !ItemStack.isSameItemSameComponents(output, result))) {
                    return null;
                }
                limit = (result.getMaxStackSize() * multiplier - output.getCount()) / result.getCount();
                if (prepareResult != null) {
                    limit = Math.min(limit, 1);
                }
            }
            if (fluidInput != null) {
                if (incoming.isEmpty() || !fluidInput.matches().test(incoming.getFluid())) {
                    return null;
                }
                if (incoming.getAmount() < fluidInput.amount()) {
                    return null;
                }
                if (fluidInput.role() == ConsumptionRole.RAW_MATERIAL) {
                    limit = Math.min(limit, incoming.getAmount() / fluidInput.amount());
                }
                // FUEL: one fixed tank amount per settlement; CATALYST: one fixed presence check, never consumed.
            }
            if (fluidOutput != null) {
                if (fluidOutput.returnInput() && (fluidInput == null || incoming.isEmpty())) {
                    return null;
                }
                Fluid outFluid = fluidOutput.resolve(incoming.getFluid());
                if (!direct) {
                    if (!outgoing.isEmpty() && !FluidStack.isSameFluidSameComponents(new FluidStack(outFluid, fluidOutput.amount()), outgoing)) {
                        return null;
                    }
                    long capacity = (long) WorldSimulatorBlockEntity.TANK_CAPACITY * multiplier - outgoing.getAmount();
                    if (fluidOutput.timing() == OutputTiming.PER_BATCH) {
                        limit = Math.min(limit, (int) (capacity / fluidOutput.amount()));
                    } else if (capacity < fluidOutput.amount()) {
                        return null;
                    }
                }
            }
            int totalRequired = totalRequired();
            if (limit <= 0 || totalRequired > MAX_INPUT_ITEMS) {
                return null;
            }
            int[] stock = new int[inputs.length];
            for (int slot = 0; slot < stock.length; slot++) {
                stock[slot] = inputs[slot].getCount();
            }
            var bySlots = new TreeMap<Integer, int[]>();
            for (var requirement : requirements) {
                int mask = 0;
                for (int slot = 0; slot < inputs.length; slot++) {
                    if (stock[slot] > 0 && requirement.matches.test(inputs[slot])) {
                        mask |= 1 << slot;
                    }
                }
                if (mask == 0) {
                    return null;
                }
                int role = switch (requirement.role) {
                    case RAW_MATERIAL -> 0;
                    case FUEL -> 1;
                    case CATALYST -> requirement.catalystPerBatch ? 3 : 2;
                };
                bySlots.computeIfAbsent(mask, ignored -> new int[4])[role] += requirement.count;
            }
            var demands = bySlots.entrySet().stream().map(e ->
                    new BatchAllocation.Demand(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2], e.getValue()[3])).toList();
            var allocation = BatchAllocation.maximum(stock, demands, limit);
            if (allocation == null) {
                return null;
            }
            FluidStack produced = FluidStack.EMPTY;
            if (fluidOutput != null) {
                produced = new FluidStack(fluidOutput.resolve(incoming.getFluid()), fluidOutput.totalAmount(allocation.batches()));
            }
            return new Plan(this, allocation, produced);
        }
    }

    // AE2's native counter wraps every 100 pairs within a millisecond. Keep pairs distinct
    // even when a bulk operation or a loop ticker completes more than that on the server thread.
    private static long lastPairFrequency;

    private static void assignPairFrequency(ItemStack pair) {
        QuantumBridgeBlockEntity.assignFrequency(pair);
        var component = appeng.api.ids.AEComponents.ENTANGLED_SINGULARITY_ID;
        lastPairFrequency = Math.max(lastPairFrequency + 1, pair.getOrDefault(component, 0L));
        pair.set(component, lastPairFrequency);
    }

    static void invalidate(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            synchronized (CACHE) {
                CACHE.remove(event.getPlayerList().getServer());
            }
        }
    }

    static List<Entry> entries(MinecraftServer server) {
        synchronized (CACHE) {
            long revision = WorldSimulatorContent.configRevision()
                    + com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.revision();
            var recipeManager = server.getRecipeManager();
            var cached = CACHE.get(server);
            if (cached == null || cached.configRevision != revision || cached.recipeManager != recipeManager) {
                cached = new Cached(revision, recipeManager, discover(recipeManager.getRecipes(), server.registryAccess()));
                CACHE.put(server, cached);
            }
            return cached.entries;
        }
    }

    public static List<RecipeType<?>> supportedTypes() {
        var types = new ArrayList<RecipeType<?>>();
        for (String id : List.of("ae2:transform", "justdirethings:fluiddroprecipe",
                "justdirethings:goospreadrecipe", "justdirethings:goospreadrecipe_tag",
                "ae2lt:lightning_strike", "ae2lt:lightning_transform", "ae2_gvt:explosion", "ae2_gvt:hole_conversion")) {
            BuiltInRegistries.RECIPE_TYPE.getOptional(ResourceLocation.parse(id)).ifPresent(types::add);
        }
        return List.copyOf(types);
    }

    public record DisplayInput(List<Item> alternatives, boolean retained, int count) {}
    public record Display(ResourceLocation id, List<DisplayInput> items, List<Fluid> fluidInputs,
                          int fluidInputAmount, int fluidOutputAmount, ItemStack output, List<Fluid> fluidOutputs) {}
    private record InputKey(List<Item> alternatives, boolean retained) {}

    public static List<Display> displays(Iterable<RecipeHolder<?>> recipes, RegistryAccess registries) {
        var items = new LinkedHashMap<Item, ItemStack>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR) {
                items.put(item, item.getDefaultInstance());
            }
        }
        var displays = new ArrayList<Display>();
        for (var entry : discover(recipes, registries)) {
            var requirements = new LinkedHashMap<InputKey, Integer>();
            for (var requirement : entry.requirements) {
                var alternatives = items.entrySet().stream()
                        .filter(item -> requirement.matches.test(item.getValue())).map(Map.Entry::getKey).toList();
                if (!alternatives.isEmpty()) {
                    requirements.merge(new InputKey(alternatives, requirement.role == ConsumptionRole.CATALYST), requirement.count, Integer::sum);
                }
            }
            var displayInputs = requirements.entrySet().stream().map(e ->
                    new DisplayInput(e.getKey().alternatives, e.getKey().retained, e.getValue())).toList();
            var fluidInputs = new ArrayList<Fluid>();
            if (entry.fluidInput != null) {
                for (Fluid fluid : BuiltInRegistries.FLUID) {
                    if (fluid.defaultFluidState().isSource() && entry.fluidInput.matches().test(fluid)) {
                        fluidInputs.add(fluid);
                    }
                }
            }
            List<Fluid> fluidOutputs = entry.fluidOutput == null ? List.of()
                    : entry.fluidOutput.returnInput() ? fluidInputs : List.of(entry.fluidOutput.fluid());
            if (!displayInputs.isEmpty() && displayInputs.size() <= WorldSimulatorBlockEntity.INPUT_SLOTS) {
                displays.add(new Display(entry.id, displayInputs, List.copyOf(fluidInputs),
                        entry.fluidInput == null ? 0 : entry.fluidInput.amount(),
                        entry.fluidOutput == null ? 0 : entry.fluidOutput.amount(), entry.result,
                        List.copyOf(fluidOutputs)));
            }
        }
        return List.copyOf(displays);
    }

    private static List<Entry> discover(Iterable<RecipeHolder<?>> recipes, RegistryAccess registries) {
        var entries = new ArrayList<Entry>();
        var recurrence = ResourceLocation.parse("ae2lpt:singularity_recurrence");
        var recrystCfg = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.recrystallizer();
        if (recrystCfg.worldSingularityImmersionEnabled()
                && WorldSimulatorContent.permits(recurrence.toString(), "ae2lpt:fluid_immersion")) {
            var matterBall = appeng.core.definitions.AEItems.MATTER_BALL;
            var singularity = appeng.core.definitions.AEItems.SINGULARITY;
            entries.add(new Entry(recurrence, 0, List.of(Requirement.raw(stack -> stack.is(matterBall.asItem()), 1)),
                    FluidInput.raw(fluid -> com.example.ae2lightoptimizer.entropy.EntropyContent.SOURCE.get().isSame(fluid), 1000),
                    null, singularity.stack(recrystCfg.worldSingularityYield()), null));
        }
        // 1000 mB lava (raw material) with pointed dripstone and cauldron catalysts -> 1250 mB lava per batch.
        var lavaRenewal = ResourceLocation.parse(WorldSimulatorExtraRecipes.LAVA_RENEWAL_ID);
        if (WorldSimulatorContent.permits(lavaRenewal.toString(), WorldSimulatorExtraRecipes.LAVA_RENEWAL_TYPE)) {
            entries.add(new Entry(lavaRenewal, WorldSimulatorExtraRecipes.RECIPE_PRIORITY, List.of(
                            Requirement.catalyst(stack -> stack.is(Items.POINTED_DRIPSTONE), 1),
                            Requirement.catalyst(stack -> stack.is(Items.CAULDRON), 1)),
                    FluidInput.raw(fluid -> "minecraft:lava".equals(BuiltInRegistries.FLUID.getKey(fluid).toString()),
                            WorldSimulatorExtraRecipes.LAVA_RENEWAL_INPUT_MB),
                    FluidOutput.perBatch(Fluids.LAVA, WorldSimulatorExtraRecipes.LAVA_RENEWAL_OUTPUT_MB),
                    ItemStack.EMPTY, null));
        }
        for (var holder : recipes) {
            var id = holder.id();
            var recipe = holder.value();
            var type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
            if (type == null) continue; // Custom recipe types from other mods may not be registered in the vanilla recipe-type registry.
            if (!WorldSimulatorContent.permits(id.toString(), type.toString())) {
                continue;
            }
            try {
                if (WorldSimulatorExtraRecipes.isGooSpreadType(type.toString())) {
                    entries.addAll(gooSpread(id, encode(recipe, registries), registries));
                    continue;
                }
                Entry entry = switch (type.toString()) {
                    case "ae2:transform" -> transform(id, (TransformRecipe) recipe);
                    case "justdirethings:fluiddroprecipe" -> fluidDrop(id, encode(recipe, registries), registries);
                    case "ae2lt:lightning_strike" -> lightning(id, encode(recipe, registries));
                    case "ae2lt:lightning_transform" -> lightningTransform(id, encode(recipe, registries), registries);
                    case "ae2_gvt:explosion" -> gravityExplosion(id, encode(recipe, registries), registries);
                    case "ae2_gvt:hole_conversion" -> gravityHole(id, encode(recipe, registries), registries);
                    default -> null;
                };
                if (entry != null) {
                    entries.add(entry);
                }
            } catch (RuntimeException ex) {
                LOG.warn("Cannot import world simulator recipe {}", id, ex);
            }
        }
        var special = ResourceLocation.parse("ae2lt:overload_tnt_mysterious_cell");
        if (ModList.get().isLoaded("ae2lt") && WorldSimulatorContent.permits(special.toString(), "ae2lt:overload_tnt")) {
            try {
                var entry = overload(special);
                if (entry != null) {
                    entries.add(entry);
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                LOG.warn("Cannot import Lightning Tech overload TNT recipe", ex);
            }
        }
        crystalGrowth(entries);
        concreteSolidification(entries);
        entries.sort(Comparator.comparingInt(Entry::priority).reversed()
                .thenComparing(Comparator.comparingInt(Entry::totalRequired).reversed())
                .thenComparing(Comparator.comparingInt((Entry e) -> e.requirements().size()).reversed())
                .thenComparing(entry -> entry.id().toString()));
        return List.copyOf(entries);
    }

    private static List<Entry> gooSpread(ResourceLocation id, JsonObject json, RegistryAccess registries) {
        int tier = json.has("tierRequirement") ? json.get("tierRequirement").getAsInt() : 0;
        JsonElement input = json.get("input");
        JsonElement output = json.get("output");
        if (input == null || output == null) return List.of();
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var outputState = BlockState.CODEC.parse(ops, blockStateData(output)).getOrThrow();
        var outputFluid = outputState.getFluidState();
        net.minecraft.world.level.material.FluidState inputFluid = null;
        boolean taggedInput = input.isJsonObject() && input.getAsJsonObject().has("tag")
                || input.isJsonPrimitive() && input.getAsJsonPrimitive().isString() && input.getAsString().startsWith("#");
        if (!taggedInput) {
            try {
                inputFluid = BlockState.CODEC.parse(ops, blockStateData(input)).getOrThrow().getFluidState();
            } catch (RuntimeException ignored) {
                // Plain item/block-id strings are handled by gooInputRequirement below.
            }
        }
        if (inputFluid != null && inputFluid.isSource() && outputFluid.isSource()) {
            // JDT fluid-block goo recipes have no item forms; model one source block as 1,000 mB fluid conversion.
            return gooFluidSpread(id, tier, inputFluid.getType(), outputFluid.getType());
        }
        String outputBlockId = BuiltInRegistries.BLOCK.getKey(outputState.getBlock()).toString();
        var outputSpec = WorldSimulatorExtraRecipes.gooOutput(outputBlockId, itemId -> optionalItem(itemId) != null);
        Item resultItem = optionalItem(outputSpec.itemId());
        if (resultItem == null) resultItem = optionalItem(outputBlockId);
        if (resultItem == null) return List.of();
        var blockRequirement = gooInputRequirement(input, registries);
        if (blockRequirement == null) return List.of();
        var result = new ItemStack(resultItem, outputSpec.count());
        var entries = new ArrayList<Entry>();
        for (var catalyst : WorldSimulatorExtraRecipes.gooCatalysts(tier, false)) {
            Item goo = optionalItem(catalyst.itemId());
            if (goo == null) continue;
            TagKey<Item> food = TagKey.create(Registries.ITEM,
                    ResourceLocation.parse(WorldSimulatorExtraRecipes.gooFoodTag(catalyst.tier())));
            entries.add(new Entry(variantId(id, "goo_t" + catalyst.tier()), WorldSimulatorExtraRecipes.RECIPE_PRIORITY,
                    List.of(Requirement.catalyst(stack -> stack.is(goo), 1),
                            Requirement.fuel(stack -> stack.is(food), 1),
                            blockRequirement),
                    null, null, result.copy(), null));
        }
        for (var catalyst : WorldSimulatorExtraRecipes.gooCatalysts(tier, true)) {
            Item goo = optionalItem(catalyst.itemId());
            if (goo == null) continue;
            entries.add(new Entry(variantId(id, "entropy_t" + catalyst.tier()), WorldSimulatorExtraRecipes.RECIPE_PRIORITY,
                    List.of(Requirement.catalyst(stack -> stack.is(goo), 1), blockRequirement),
                    FluidInput.raw(fluid -> com.example.ae2lightoptimizer.entropy.EntropyContent.SOURCE.get().isSame(fluid),
                            WorldSimulatorExtraRecipes.ENTROPY_PER_FE_GOO),
                    null, result.copy(), null));
        }
        return entries;
    }

    private static List<Entry> gooFluidSpread(ResourceLocation id, int tier, Fluid source, Fluid target) {
        var entries = new ArrayList<Entry>();
        for (var catalyst : WorldSimulatorExtraRecipes.gooCatalysts(tier, false)) {
            Item goo = optionalItem(catalyst.itemId());
            if (goo == null) continue;
            TagKey<Item> food = TagKey.create(Registries.ITEM,
                    ResourceLocation.parse(WorldSimulatorExtraRecipes.gooFoodTag(catalyst.tier())));
            entries.add(new Entry(variantId(id, "goo_t" + catalyst.tier()), WorldSimulatorExtraRecipes.RECIPE_PRIORITY,
                    List.of(Requirement.catalyst(stack -> stack.is(goo), 1),
                            Requirement.fuel(stack -> stack.is(food), 1)),
                    FluidInput.raw(fluid -> fluid == source, 1000),
                    FluidOutput.perBatch(target, 1000), ItemStack.EMPTY, null));
        }
        // FE goo needs 10 mB entropy and the source fluid in the single input tank at once; not representable here.
        return entries;
    }

    private static Requirement gooInputRequirement(JsonElement input, RegistryAccess registries) {
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        String tagName = null;
        if (input.isJsonObject()) {
            var object = input.getAsJsonObject();
            if (object.has("tag") && object.get("tag").isJsonPrimitive()) tagName = object.get("tag").getAsString();
        } else if (input.isJsonPrimitive() && input.getAsJsonPrimitive().isString()) {
            String raw = input.getAsString();
            if (raw.startsWith("#")) {
                tagName = raw.substring(1);
            } else {
                Item item = optionalItem(raw);
                return item == null ? null : Requirement.raw(stack -> stack.is(item), 1);
            }
        }
        if (tagName != null) {
            if (tagName.startsWith("#")) tagName = tagName.substring(1);
            TagKey<Block> blockTag = TagKey.create(Registries.BLOCK, ResourceLocation.parse(tagName));
            return Requirement.raw(stack -> stack.getItem() instanceof BlockItem blockItem
                    && blockItem.getBlock().defaultBlockState().is(blockTag), 1);
        }
        var state = BlockState.CODEC.parse(ops, blockStateData(input)).getOrThrow();
        Item item = state.getBlock().asItem();
        return item == Items.AIR ? null : Requirement.raw(stack -> stack.is(item), 1);
    }

    private static ResourceLocation variantId(ResourceLocation base, String suffix) {
        return ResourceLocation.fromNamespaceAndPath(base.getNamespace(), base.getPath() + "/" + suffix);
    }

    private static void crystalGrowth(List<Entry> entries) {
        TagKey<Block> budding = TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:budding_blocks"));
        var catalysts = new LinkedHashMap<String, List<Item>>();
        var families = new LinkedHashMap<String, WorldSimulatorExtraRecipes.CrystalFamily>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!block.defaultBlockState().is(budding)) continue;
            var key = BuiltInRegistries.BLOCK.getKey(block);
            var family = WorldSimulatorExtraRecipes.crystalFamily(key.toString());
            if (family == null) continue;
            Item item = block.asItem();
            if (item == Items.AIR) continue;
            catalysts.computeIfAbsent(family.key(), ignored -> new ArrayList<>()).add(item);
            families.putIfAbsent(family.key(), family);
        }
        for (var entry : families.entrySet()) {
            var family = entry.getValue();
            var items = catalysts.getOrDefault(entry.getKey(), List.of());
            if (items.isEmpty()) continue;
            ResourceLocation recipeId = ResourceLocation.fromNamespaceAndPath("ae2lpt",
                    "crystal_growth/" + family.key());
            if (!WorldSimulatorContent.permits(recipeId.toString(), WorldSimulatorExtraRecipes.CRYSTAL_GROWTH_TYPE)) {
                continue;
            }
            Item product = optionalItem(family.outputItemId());
            if (product == null) continue;
            java.util.Set<Item> familyCatalysts = java.util.Set.copyOf(items);
            Requirement catalyst = Requirement.catalystPerBatch(stack -> familyCatalysts.contains(stack.getItem()), 1);
            entries.add(new Entry(recipeId, WorldSimulatorExtraRecipes.RECIPE_PRIORITY, List.of(catalyst),
                    FluidInput.fuel(fluid -> fluid.defaultFluidState().isSource()
                            && "minecraft:water".equals(BuiltInRegistries.FLUID.getKey(fluid).toString()),
                            WorldSimulatorExtraRecipes.WATER_PER_CRYSTAL_GROWTH),
                    null, new ItemStack(product, family.outputCount()), null, true));
        }
    }

    private static void concreteSolidification(List<Entry> entries) {
        for (String color : WorldSimulatorExtraRecipes.CONCRETE_COLORS) {
            ResourceLocation recipeId = ResourceLocation.parse(WorldSimulatorExtraRecipes.concreteRecipeId(color));
            if (!WorldSimulatorContent.permits(recipeId.toString(), WorldSimulatorExtraRecipes.CONCRETE_SOLIDIFICATION_TYPE)) {
                continue;
            }
            Item powder = optionalItem(WorldSimulatorExtraRecipes.concretePowderItem(color));
            Item concrete = optionalItem(WorldSimulatorExtraRecipes.concreteItem(color));
            if (powder == null || concrete == null) continue;
            entries.add(new Entry(recipeId, WorldSimulatorExtraRecipes.RECIPE_PRIORITY,
                    List.of(Requirement.raw(stack -> stack.is(powder), 1)),
                    FluidInput.fuel(fluid -> fluid.defaultFluidState().isSource()
                            && "minecraft:water".equals(BuiltInRegistries.FLUID.getKey(fluid).toString()),
                            WorldSimulatorExtraRecipes.CONCRETE_WATER_MB),
                    FluidOutput.returnInputPerSettlement(WorldSimulatorExtraRecipes.CONCRETE_WATER_MB),
                    new ItemStack(concrete), null));
        }
    }

    private static Entry transform(ResourceLocation id, TransformRecipe recipe) {
        var requirements = new ArrayList<Requirement>();
        // The raw field preserves the 64 repeated ingredients of the infinite cell.
        for (Ingredient ingredient : recipe.ingredients) {
            requirements.add(Requirement.raw(ingredient::test, 1));
        }
        var circumstance = recipe.circumstance;
        var output = recipe.output.copy();
        if (requirements.isEmpty() || output.isEmpty()) {
            return null;
        }
        if (circumstance.isExplosion()) {
            requirements.add(Requirement.fuel(stack -> stack.is(EXPLOSIVES), 1));
            return new Entry(id, 0, requirements, null, null, output,
                    AEItems.QUANTUM_ENTANGLED_SINGULARITY.is(output) && output.getCount() > 1
                            ? WorldRecipeCatalog::assignPairFrequency : null);
        }
        return circumstance.isFluid() ? new Entry(id, 0, requirements,
                FluidInput.raw(fluid -> circumstance.isFluid(fluid.defaultFluidState()), 1000),
                FluidOutput.returnInputPerBatch(1000), output, null) : null;
    }

    @SuppressWarnings("unchecked")
    private static <R extends Recipe<?>> JsonObject encode(R recipe, RegistryAccess registries) {
        var codec = (com.mojang.serialization.MapCodec<R>) recipe.getSerializer().codec();
        return codec.codec().encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), recipe)
                .getOrThrow().getAsJsonObject();
    }

    private static Entry fluidDrop(ResourceLocation id, JsonObject json, RegistryAccess registries) {
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var input = BlockState.CODEC.parse(ops, blockStateData(json.get("input"))).getOrThrow().getFluidState();
        var output = BlockState.CODEC.parse(ops, blockStateData(json.get("output"))).getOrThrow().getFluidState();
        if (!input.isSource() || !output.isSource()) {
            return null;
        }
        return new Entry(id, 0, List.of(Requirement.raw(stack -> stack.is(item(json.get("catalyst").getAsString())), 1)),
                FluidInput.raw(fluid -> fluid == input.getType(), 1000),
                FluidOutput.perBatch(output.getType(), 1000), ItemStack.EMPTY, null);
    }

    private static JsonElement blockStateData(JsonElement data) {
        if (data.isJsonObject() && data.getAsJsonObject().has("id")) {
            var source = data.getAsJsonObject();
            var vanilla = new JsonObject();
            vanilla.add("Name", source.get("id"));
            if (source.has("properties")) {
                vanilla.add("Properties", source.get("properties"));
            }
            return vanilla;
        }
        return data;
    }

    private static Entry lightning(ResourceLocation id, JsonObject json) {
        var requirements = new ArrayList<Requirement>();
        requirements.add(Requirement.raw(stack -> stack.is(blockItem(json.get("center_input"))), 1));
        for (var element : json.getAsJsonArray("requirements")) {
            var requirement = element.getAsJsonObject();
            Item block = blockItem(requirement.get("block"));
            boolean consumed = !requirement.has("consume") || requirement.get("consume").getAsBoolean();
            requirements.add(consumed ? Requirement.raw(stack -> stack.is(block), 1) : Requirement.catalyst(stack -> stack.is(block), 1));
        }
        requirements.add(Requirement.catalyst(stack -> stack.is(Items.LIGHTNING_ROD), 1));
        var result = blockItem(json.get("center_output")).getDefaultInstance();
        return new Entry(id, 0, requirements, null, null, result, null);
    }

    private static Entry lightningTransform(ResourceLocation id, JsonObject json, RegistryAccess registries) {
        var inputs = json.getAsJsonArray("inputs");
        if (inputs == null || inputs.isEmpty()) {
            return null;
        }
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        int priority = json.has("priority") ? json.get("priority").getAsInt() : 0;
        var requirements = new ArrayList<Requirement>();
        int total = 1; // Reserve 1 retained Lightning Rod to simulate the lightning strike.
        for (var element : inputs) {
            var input = element.getAsJsonObject();
            var ingredient = Ingredient.CODEC_NONEMPTY.parse(ops, input.get("ingredient")).getOrThrow();
            int count = input.get("count").getAsInt();
            if (count <= 0 || count > MAX_INPUT_ITEMS - total) {
                return null;
            }
            total += count;
            requirements.add(Requirement.raw(ingredient::test, count));
        }
        requirements.add(Requirement.catalyst(stack -> stack.is(Items.LIGHTNING_ROD), 1));
        var result = ItemStack.STRICT_CODEC.parse(ops, json.get("result")).getOrThrow();
        if (result.isEmpty()) {
            return null;
        }
        return new Entry(id, priority, requirements, null, null, result, null);
    }

    private static Entry gravityExplosion(ResourceLocation id, JsonObject json, RegistryAccess registries) {
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var requirements = new ArrayList<Requirement>();
        var center = Ingredient.CODEC_NONEMPTY.parse(ops, json.get("center")).getOrThrow();
        requirements.add(Requirement.raw(center::test, 1));
        requirements.add(Requirement.fuel(stack -> stack.is(EXPLOSIVES), 1));
        if (json.has("ingredients")) {
            for (var element : json.getAsJsonArray("ingredients")) {
                var entry = element.getAsJsonObject().deepCopy();
                int count = entry.has("count") ? entry.remove("count").getAsInt() : 1;
                if (count <= 0 || count > MAX_INPUT_ITEMS) return null;
                var ingredient = Ingredient.CODEC_NONEMPTY.parse(ops,
                        entry.has("ingredient") ? entry.get("ingredient") : entry).getOrThrow();
                requirements.add(Requirement.raw(ingredient::test, count));
            }
        }
        ItemStack result;
        if (json.has("block")) {
            result = blockItem(json.get("block")).getDefaultInstance();
        } else {
            var results = json.getAsJsonArray("results");
            if (results == null || results.size() != 1) return null;
            result = ItemStack.STRICT_CODEC.parse(ops, results.get(0)).getOrThrow();
        }
        int priority = json.has("priority") ? json.get("priority").getAsInt() : 0;
        return new Entry(id, priority, requirements, null, null, result, null);
    }

    private static Entry gravityHole(ResourceLocation id, JsonObject json, RegistryAccess registries) {
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var ingredient = Ingredient.CODEC_NONEMPTY.parse(ops, json.get("ingredient")).getOrThrow();
        String hole = json.get("hole").getAsString();
        if (!hole.equals("black") && !hole.equals("white")) return null;
        var catalyst = item("ae2_gvt:" + hole + "_hole");
        var result = ItemStack.STRICT_CODEC.parse(ops, json.get("result")).getOrThrow();
        return new Entry(id, 0, List.of(Requirement.raw(ingredient::test, 1), Requirement.catalyst(stack -> stack.is(catalyst), 1)),
                null, null, result, null);
    }

    private static Item blockItem(JsonElement id) {
        Block block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id.getAsString())).orElseThrow();
        if (block.asItem() == Items.AIR) {
            throw new IllegalArgumentException("Block has no item form: " + id);
        }
        return block.asItem();
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow();
    }

    private static Item optionalItem(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).filter(item -> item != Items.AIR).orElse(null);
    }


    private static Entry overload(ResourceLocation id) throws ReflectiveOperationException {
        String trigger = "ae2lt:lightning_collapse_matrix";
        var config = Class.forName("com.moakiee.ae2lt.config.AE2LTCommonConfig");
        if (!(boolean) config.getMethod("easterEggEnabled").invoke(null)) {
            return null;
        }
        trigger = (String) config.getMethod("easterEggItem").invoke(null);
        var result = item("ae2lt:mysterious_cell").getDefaultInstance();
        var initialize = result.getItem().getClass().getMethod("initializeOuterCell", ItemStack.class);
        Item triggerItem = item(trigger);
        Item overloadTnt = item("ae2lt:overload_tnt");
        return new Entry(id, 0, List.of(Requirement.raw(stack -> stack.is(triggerItem), 1),
                        Requirement.fuel(stack -> stack.is(overloadTnt), 1)),
                null, null, result, stack -> {
                    try {
                        initialize.invoke(null, stack);
                    } catch (ReflectiveOperationException ex) {
                        throw new IllegalStateException("Lightning Tech could not initialize its mysterious cell", ex);
                    }
                });
    }
}
