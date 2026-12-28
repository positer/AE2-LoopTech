package com.example.ae2lightoptimizer.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

final class WorldRecipeCatalogAdditionsContractTest {
    private static String read(String relative) throws Exception {
        return Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer", relative));
    }

    @Test
    void importsBothJdtGooRecipeTypesWithFoodVariantsAndEntropyVariants() throws Exception {
        String catalog = read("world/WorldRecipeCatalog.java");
        assertTrue(catalog.contains("\"justdirethings:goospreadrecipe\""));
        assertTrue(catalog.contains("\"justdirethings:goospreadrecipe_tag\""));
        assertTrue(catalog.contains("WorldSimulatorExtraRecipes.isGooSpreadType(type.toString())"));
        assertTrue(catalog.contains("server.getRecipeManager()"));
        assertTrue(catalog.contains("cached.recipeManager != recipeManager"));
        assertTrue(catalog.contains("discover(recipeManager.getRecipes(), server.registryAccess())"));
        int start = catalog.indexOf("private static List<Entry> gooSpread(");
        int end = catalog.indexOf("private static Requirement gooInputRequirement(");
        assertTrue(start >= 0 && end > start);
        String goo = catalog.substring(start, end);
        assertTrue(goo.contains("json.get(\"tierRequirement\")"));
        assertTrue(goo.contains("if (input == null || output == null) return List.of();"));
        assertTrue(goo.contains("gooOutput(outputBlockId, itemId -> optionalItem(itemId) != null)"));
        assertTrue(goo.contains("WorldSimulatorExtraRecipes.gooCatalysts(tier, false)"));
        assertTrue(goo.contains("WorldSimulatorExtraRecipes.gooCatalysts(tier, true)"));
        assertTrue(goo.contains("WorldSimulatorExtraRecipes.gooFoodTag(catalyst.tier())"));
        assertTrue(goo.contains("Requirement.catalyst(stack -> stack.is(goo), 1)"));
        assertTrue(goo.contains("Requirement.fuel(stack -> stack.is(food), 1)"));
        assertTrue(goo.contains("FluidInput.raw(fluid -> com.example.ae2lightoptimizer.entropy.EntropyContent.SOURCE.get().isSame(fluid),"));
        assertTrue(goo.contains("WorldSimulatorExtraRecipes.ENTROPY_PER_FE_GOO"));
        assertTrue(goo.contains("EntropyContent.SOURCE.get().isSame(fluid)"));
        assertTrue(goo.contains("blockRequirement"));
        String input = catalog.substring(end, catalog.indexOf("private static ResourceLocation variantId(", end) > 0
                ? catalog.indexOf("private static ResourceLocation variantId(", end)
                : catalog.indexOf("private static Identifier variantId(", end));
        assertTrue(input.contains("object.get(\"tag\")"));
        assertTrue(input.contains("blockItem.getBlock().defaultBlockState().is(blockTag)"));
        assertTrue(input.contains("BlockState.CODEC.parse(ops, blockStateData(input))")
                || input.contains("blockStateData(input)"));
    }

    @Test
    void crystalGrowthReadsBuddingTagRetainsCatalystAndConsumesConfiguredWater() throws Exception {
        String catalog = read("world/WorldRecipeCatalog.java");
        int start = catalog.indexOf("private static void crystalGrowth(");
        int end = catalog.indexOf("private static Entry transform(", start);
        assertTrue(start >= 0 && end > start);
        String crystal = catalog.substring(start, end);
        assertTrue(crystal.contains("c:budding_blocks"));
        assertTrue(crystal.contains("block.defaultBlockState().is(budding)"));
        assertTrue(crystal.contains("WorldSimulatorExtraRecipes.crystalFamily(key.toString())"));
        assertTrue(crystal.contains("Requirement.catalystPerBatch(stack -> familyCatalysts.contains(stack.getItem()), 1)"));
        assertTrue(crystal.contains("WorldSimulatorExtraRecipes.CRYSTAL_GROWTH_TYPE"));
        assertTrue(crystal.contains("FluidInput.fuel("));
        assertTrue(crystal.contains("WorldSimulatorExtraRecipes.WATER_PER_CRYSTAL_GROWTH"));
        String shared = Files.readString(Path.of("../../shared/src/main/java/com/example/ae2lightoptimizer/world/WorldSimulatorExtraRecipes.java"));
        assertTrue(shared.contains("family(\"extendedae_entro\", \"extendedae:entro_crystal\", 4, \"extendedae\","));
        assertTrue(shared.contains("family(\"ae2_quartz\", \"ae2:certus_quartz_crystal\", 4, \"ae2\","));
        assertTrue(crystal.contains("new ItemStack(product, family.outputCount())"));
        assertTrue(crystal.contains("fluid.defaultFluidState().isSource()"));
        assertTrue(crystal.contains("\"minecraft:water\".equals"));
    }

    @Test
    void planAndFinishUsePerRecipeFluidAmountAndViewersShowThatAmount() throws Exception {
        String catalog = read("world/WorldRecipeCatalog.java");
        assertTrue(catalog.contains("role.consumedAmount(amount, batches)"));
        assertTrue(catalog.contains("incoming.getAmount() / fluidInput.amount()"));
        assertTrue(catalog.contains("entry.fluidInput == null ? 0 : entry.fluidInput.amount()"));
        String blockEntity = read("world/WorldSimulatorBlockEntity.java");
        assertTrue(blockEntity.contains("int used = entry.fluidInput().consumedFor(batches);"));
        assertTrue(blockEntity.contains("int consumed = recipe.fluidInput().consumedFor(count);"));
        assertTrue(blockEntity.contains("input.getAmount() - consumed"));
        assertFalse(blockEntity.contains("1000L * count"));
        for (String plugin : List.of("client/WorldSimulatorJeiPlugin.java", "client/WorldSimulatorEmiPlugin.java")) {
            String source = read(plugin);
            assertTrue(source.contains("recipe.fluidInputAmount()"), plugin);
        }
        assertTrue(read("client/WorldSimulatorJeiPlugin.java")
                .contains("recipe.fluidInputs().forEach(fluid -> slot.addFluidStack(fluid, fluidAmount))"));
        assertTrue(read("client/WorldSimulatorEmiPlugin.java").contains("EmiStack.of(fluid, fluidAmount)"));
    }

    @Test
    void simulatorAllocatesNonConflictingPlansInOneCycleAndRespectsVisibleOutputs() throws Exception {
        String blockEntity = read("world/WorldSimulatorBlockEntity.java");
        assertTrue(blockEntity.contains("private List<WorldRecipeCatalog.Plan> plans = List.of();"));
        assertTrue(blockEntity.contains("plans = current == null ? List.of() : findPlans(entries, current);"));
        assertTrue(blockEntity.contains("for (var batch : plans)"));
        assertTrue(blockEntity.contains("private static boolean sameRecipes("));
        int start = blockEntity.indexOf("private static List<WorldRecipeCatalog.Plan> findPlans(");
        int end = blockEntity.indexOf("private boolean finish(", start);
        assertTrue(start >= 0 && end > start);
        String planner = blockEntity.substring(start, end);
        assertTrue(planner.contains("var candidate = entry.plan(remaining, plannedOutput, entryFluid, plannedOutFluid,"));
        assertTrue(planner.contains("int left = remaining[slot].getCount() - consumed[slot];"));
        assertTrue(planner.contains("remainingFluid = left > 0 ? remainingFluid.copyWithAmount(left) : FluidStack.EMPTY;"));
        assertTrue(planner.contains("if (!stock.direct())"));
        assertTrue(planner.contains("plannedOutput = plannedOutput.isEmpty()"));
        assertTrue(planner.contains("plannedOutFluid = plannedOutFluid.isEmpty()"));
        assertTrue(planner.contains("planned.add(candidate);"));
        assertTrue(blockEntity.contains("var fluidCaps = fairFluidCaps(entries, stock);"));
        assertTrue(blockEntity.contains("if (cap != null && cap <= 0) continue;"));
        assertTrue(blockEntity.contains("private static IdentityHashMap<WorldRecipeCatalog.Entry, Integer> fairFluidCaps("));
        assertTrue(blockEntity.contains("boolean running = enabled && pendingOutputs.isEmpty() && (recrystallizer ? recrystallizationRecipe != null : !plans.isEmpty());"));
        assertTrue(blockEntity.contains("var prepared = new ArrayList<GenericStack>();"));
        assertTrue(blockEntity.contains("for (var output : prepared) deliver(storage, output.what(), output.amount());"));
    }

    @Test
    void singularityRecurrenceUsesMatterBallAndFourSingularitiesInSimulatorAndWorld() throws Exception {
        String catalog = read("world/WorldRecipeCatalog.java");
        int start = catalog.indexOf("var recurrence = ");
        int end = catalog.indexOf("for (var holder : recipes)", start);
        assertTrue(start >= 0 && end > start);
        String recurrence = catalog.substring(start, end);
        assertTrue(recurrence.contains("AEItems.MATTER_BALL"));
        assertTrue(recurrence.contains("Requirement.raw(stack -> stack.is(matterBall.asItem()), 1)"));
        assertTrue(recurrence.contains("FluidInput.raw("));
        assertTrue(recurrence.contains("recrystCfg.worldSingularityImmersionEnabled()"));
        assertTrue(recurrence.contains("singularity.stack(recrystCfg.worldSingularityYield())"));
        assertFalse(recurrence.contains("stack(64)"));
        assertFalse(recurrence.contains("item(singularity.asItem(), true)"));
        assertTrue(recurrence.contains("EntropyContent.SOURCE.get().isSame(fluid)"));
        String entropy = read("entropy/EntropyContent.java");
        int tick = entropy.indexOf("private static void entityTick(");
        assertTrue(tick >= 0);
        String entityTick = entropy.substring(tick);
        assertTrue(entityTick.contains("item.getItem().is(AEItems.MATTER_BALL.asItem())"));
        assertTrue(entityTick.contains("worldSingularityImmersionEnabled()"));
        assertTrue(entityTick.contains("AEItems.SINGULARITY.stack(recrystCfg.worldSingularityYield())")
                || entityTick.contains("worldSingularityYield()"));
        assertFalse(entityTick.contains("AEItems.SINGULARITY.stack(64)"));
        assertFalse(entityTick.contains("item.getItem().is(AEItems.SINGULARITY.asItem())"));
    }

    @Test
    void concreteSolidificationUsesFixedWaterPerBatchAndDirectMeDeliverySameTick() throws Exception {
        String catalog = read("world/WorldRecipeCatalog.java");
        assertTrue(catalog.contains("if (fluidInput.role() == ConsumptionRole.RAW_MATERIAL) {"));
        assertTrue(catalog.contains("if (incoming.getAmount() < fluidInput.amount()) {"));
        int start = catalog.indexOf("private static void concreteSolidification(");
        int end = catalog.indexOf("private static Entry transform(", start);
        assertTrue(start >= 0 && end > start);
        String concrete = catalog.substring(start, end);
        assertTrue(concrete.contains("WorldSimulatorExtraRecipes.CONCRETE_COLORS"));
        assertTrue(concrete.contains("WorldSimulatorExtraRecipes.CONCRETE_SOLIDIFICATION_TYPE"));
        assertTrue(concrete.contains("WorldSimulatorExtraRecipes.concretePowderItem(color)"));
        assertTrue(concrete.contains("WorldSimulatorExtraRecipes.concreteItem(color)"));
        assertTrue(concrete.contains("List.of(Requirement.raw(stack -> stack.is(powder), 1))"));
        assertTrue(concrete.contains("FluidInput.fuel("));
        assertTrue(concrete.contains("FluidOutput.returnInputPerSettlement(WorldSimulatorExtraRecipes.CONCRETE_WATER_MB)"));
        assertTrue(concrete.contains("WorldSimulatorExtraRecipes.CONCRETE_WATER_MB),"));
        String blockEntity = read("world/WorldSimulatorBlockEntity.java");
        assertTrue(blockEntity.contains("entry.fluidInput().consumedFor(batches)"));
        assertTrue(blockEntity.contains("maxBatches.add(entry.fluidInput().role() == ConsumptionRole.FUEL ? 1 : probe.items().batches());"));
        assertTrue(blockEntity.contains("if (!batch.fluidOutput().isEmpty()) {"));
        assertTrue(catalog.contains("if (type == null) continue;"));
        assertTrue(catalog.contains("return gooFluidSpread(id, tier, inputFluid.getType(), outputFluid.getType());"));
        assertTrue(catalog.contains("FluidInput.raw(fluid -> fluid == source, 1000),"));
        assertTrue(catalog.contains("FluidOutput.perBatch(target, 1000), ItemStack.EMPTY, null"));
        assertTrue(blockEntity.contains("private long deliver(MEStorage storage, AEKey key, long amount)"));
        assertTrue(blockEntity.contains("private boolean process(ServerLevel level, MEStorage storage)"));
        assertTrue(blockEntity.contains("deliver(storage, AEItemKey.of(result), (long) result.getCount() * count);"));
        assertTrue(blockEntity.contains("deliver(storage, AEFluidKey.of(batch.fluidOutput()), batch.fluidOutput().getAmount());"));
        assertTrue(blockEntity.contains("if (pendingOutputs.isEmpty() && process(level, storage)) flushOutputs(level, storage);"));
        int refill = blockEntity.indexOf("refillFromNetwork(level, grid, storage)");
        int execute = blockEntity.indexOf("process(level, storage))");
        assertTrue(refill > 0 && execute > refill);
        int flushStart = blockEntity.indexOf("private void flushOutputs(");
        int flushEnd = blockEntity.indexOf("private long stageOutput(", flushStart);
        String flush = blockEntity.substring(flushStart, flushEnd);
        int directInsert = flush.indexOf("left -= storage.insert(output.what(), left, Actionable.MODULATE, source);");
        int activeExport = flush.indexOf("if (left > 0 && activeOutput && exportFaces != 0)");
        assertTrue(directInsert > 0 && activeExport > directInsert);
    }

    @Test
    void recipesAreMigratedToRawMaterialFuelAndCatalystRoles() throws Exception {
        String catalog = read("world/WorldRecipeCatalog.java");
        assertTrue(catalog.contains("record Requirement(Predicate<ItemStack> matches, ConsumptionRole role, int count, boolean catalystPerBatch)"));
        assertTrue(catalog.contains("record FluidInput(Predicate<Fluid> matches, int amount, ConsumptionRole role)"));
        assertTrue(catalog.contains("static Requirement raw(Predicate<ItemStack> matches, int count)"));
        assertTrue(catalog.contains("static Requirement fuel(Predicate<ItemStack> matches, int count)"));
        assertTrue(catalog.contains("static Requirement catalyst(Predicate<ItemStack> matches, int count)"));
        assertTrue(catalog.contains("static FluidInput raw(Predicate<Fluid> matches, int amount)"));
        assertTrue(catalog.contains("static FluidInput fuel(Predicate<Fluid> matches, int amount)"));
        assertTrue(catalog.contains("static FluidInput catalyst(Predicate<Fluid> matches, int amount)"));
        assertFalse(catalog.contains("fluidPerCycle"));
        assertFalse(catalog.contains("returnFluid"));
        assertFalse(catalog.contains("retainedPerBatch"));
        int explosionStart = catalog.indexOf("if (circumstance.isExplosion()) {");
        assertTrue(explosionStart > 0);
        assertTrue(catalog.substring(explosionStart, explosionStart + 500).contains("Requirement.fuel(stack -> stack.is(EXPLOSIVES), 1)"));
        int gravityStart = catalog.indexOf("private static Entry gravityExplosion(");
        int gravityEnd = catalog.indexOf("private static Entry gravityHole(", gravityStart);
        assertTrue(gravityStart > 0 && gravityEnd > gravityStart);
        String gravity = catalog.substring(gravityStart, gravityEnd);
        assertTrue(gravity.contains("Requirement.fuel(stack -> stack.is(EXPLOSIVES), 1)"));
        assertTrue(gravity.contains("Requirement.raw(center::test, 1)"));
        assertTrue(gravity.contains("Requirement.raw(ingredient::test, count)"));
        int overloadStart = catalog.indexOf("private static Entry overload(");
        assertTrue(overloadStart > 0);
        String overload = catalog.substring(overloadStart);
        assertTrue(overload.contains("Requirement.fuel(stack -> stack.is(overloadTnt), 1)"));
        assertTrue(overload.contains("Requirement.raw(stack -> stack.is(triggerItem), 1)"));
        String fluidDrop = catalog.substring(catalog.indexOf("private static Entry fluidDrop("), catalog.indexOf("private static JsonElement blockStateData("));
        assertTrue(fluidDrop.contains("Requirement.raw("));
        assertTrue(fluidDrop.contains("FluidInput.raw(fluid -> fluid == input.getType(), 1000)"));
        assertTrue(fluidDrop.contains("FluidOutput.perBatch(output.getType(), 1000)"));
        String goo = catalog.substring(catalog.indexOf("private static List<Entry> gooSpread("), catalog.indexOf("private static Requirement gooInputRequirement("));
        assertEquals(2, countOccurrences(goo, "Requirement.fuel(stack -> stack.is(food), 1)"));
        String crystal = catalog.substring(catalog.indexOf("private static void crystalGrowth("), catalog.indexOf("private static void concreteSolidification("));
        assertTrue(crystal.contains("FluidInput.fuel("));
        assertTrue(crystal.contains("Requirement.catalystPerBatch("));
        String concrete = catalog.substring(catalog.indexOf("private static void concreteSolidification("), catalog.indexOf("private static Entry transform("));
        assertTrue(concrete.contains("FluidInput.fuel("));
        assertTrue(concrete.contains("FluidOutput.returnInputPerSettlement("));
        String transform = catalog.substring(catalog.indexOf("private static Entry transform("), catalog.indexOf("private static Entry fluidDrop("));
        assertTrue(transform.contains("Requirement.raw(ingredient::test, 1)"));
        assertTrue(transform.contains("FluidInput.raw("));
        assertTrue(transform.contains("FluidOutput.returnInputPerBatch(1000)"));
        String blockEntity = read("world/WorldSimulatorBlockEntity.java");
        assertFalse(blockEntity.contains("fluidPerCycle"));
        assertTrue(blockEntity.contains("int consumed = recipe.fluidInput().consumedFor(count);"));
        assertTrue(blockEntity.contains("deliver(storage, AEFluidKey.of(batch.fluidOutput()), batch.fluidOutput().getAmount());"));
        assertTrue(blockEntity.contains("if (entry.fluidInput().role() == ConsumptionRole.CATALYST) continue;"));
    }

    private static int countOccurrences(String haystack, String needle) {
        int count = 0;
        int index = 0;
        while ((index = haystack.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }

    @Test
    void acceleratedTicksCompressPullProcessOutputAndUseCraftingAwareStorage() throws Exception {
        String blockEntity = read("world/WorldSimulatorBlockEntity.java");
        assertTrue(blockEntity.contains("CYCLE_LENGTH = {20, 10, 5, 3, 1}"));
        assertTrue(blockEntity.contains("var storage = grid == null ? null : grid.getStorageService().getInventory();"));
        assertTrue(blockEntity.contains("if (storage != null) refillFromNetwork(level, grid, storage);"));
        assertTrue(blockEntity.contains("if (pendingOutputs.isEmpty() && process(level, storage)) flushOutputs(level, storage);"));
        assertTrue(blockEntity.contains("if (level instanceof ServerLevel server) {"));
        assertTrue(blockEntity.contains("storage.insert(key, amount, Actionable.MODULATE, source)"));
        assertTrue(blockEntity.contains("deliver(storage, AEItemKey.of(result), (long) result.getCount() * count);"));
        assertTrue(blockEntity.contains("deliver(storage, AEFluidKey.of(batch.fluidOutput()), batch.fluidOutput().getAmount());"));
        String tickerTarget = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/integration/LoopTickerTarget.java"));
        assertTrue(tickerTarget.contains("if (ticker != null) ticker.tick(server, target, state, entity);"));
        String ticker = read("block/LoopTickerBlockEntity.java");
        assertTrue(ticker.contains("LoopTickerTarget.accelerate(this, server, target, rate())"));
    }

    @Test
    void uiExposesRawMaterialFuelAndCatalystRulesBilingually() throws Exception {
        String screen = read("client/WorldSimulatorScreen.java");
        assertTrue(screen.contains("addToLeftToolbar(new ModeButton(() -> Icon.TAB_PROCESSING, WorldSimulatorScreen::roleTooltip, () -> {}));"));
        assertTrue(screen.contains("static List<Component> roleTooltip()"));
        assertTrue(screen.contains("tr(\"roles\")"));
        assertTrue(screen.contains("tr(\"roles.raw\")"));
        assertTrue(screen.contains("tr(\"roles.fuel\")"));
        assertTrue(screen.contains("tr(\"roles.catalyst\")"));
        assertTrue(screen.contains("if (!menu.isRecrystallizer()) tooltip.addAll(roleTooltip());"));
        String en = Files.readString(Path.of("src/main/resources/assets/ae2lpt/lang/en_us.json"));
        String zh = Files.readString(Path.of("src/main/resources/assets/ae2lpt/lang/zh_cn.json"));
        for (String key : List.of("gui.ae2lpt.world_simulator.roles", "gui.ae2lpt.world_simulator.roles.raw", "gui.ae2lpt.world_simulator.roles.fuel", "gui.ae2lpt.world_simulator.roles.catalyst")) {
            assertTrue(en.contains("\"" + key + "\""), "English UI rule key missing: " + key);
            assertTrue(zh.contains("\"" + key + "\""), "Chinese UI rule key missing: " + key);
        }
        assertTrue(en.contains("Input rules (items & fluid tank)"));
        assertTrue(en.contains("Raw materials: consumed at the batch multiplier (per-batch amount × batches)."));
        assertTrue(en.contains("Fuel: consumed once at a fixed amount per settlement round, not multiplied by batches."));
        assertTrue(en.contains("Catalysts: required but never consumed (shared catalysts or per-batch budding blocks)."));
        assertTrue(zh.contains("投入规则（物品与流体槽）"));
        assertTrue(zh.contains("原材料：按批整倍率消耗（每批用量 × 批次数）。"));
        assertTrue(zh.contains("燃料：每轮结算只消耗一次固定量，不随批次数倍增。"));
        assertTrue(zh.contains("催化剂：只要求存在、永不消耗（共享催化剂或每批母岩）。"));
    }

    @Test
    void lavaRenewalUsesRawLavaWithDripstoneAndCauldronCatalystsFor1250Output() throws Exception {
        assertEquals(1000, WorldSimulatorExtraRecipes.LAVA_RENEWAL_INPUT_MB);
        assertEquals(1250, WorldSimulatorExtraRecipes.LAVA_RENEWAL_OUTPUT_MB);
        assertEquals("ae2lpt:lava_renewal", WorldSimulatorExtraRecipes.LAVA_RENEWAL_ID);
        assertEquals("ae2lpt:lava_renewal", WorldSimulatorExtraRecipes.LAVA_RENEWAL_TYPE);
        String catalog = read("world/WorldRecipeCatalog.java");
        int start = catalog.indexOf("var lavaRenewal = ");
        int end = catalog.indexOf("for (var holder : recipes)", start);
        assertTrue(start >= 0 && end > start);
        String lava = catalog.substring(start, end);
        assertTrue(lava.contains("WorldSimulatorExtraRecipes.LAVA_RENEWAL_ID"));
        assertTrue(lava.contains("WorldSimulatorExtraRecipes.LAVA_RENEWAL_TYPE"));
        assertTrue(lava.contains("Requirement.catalyst(stack -> stack.is(Items.POINTED_DRIPSTONE), 1)"));
        assertTrue(lava.contains("Requirement.catalyst(stack -> stack.is(Items.CAULDRON), 1)"));
        assertTrue(lava.contains("FluidInput.raw(fluid -> \"minecraft:lava\".equals(BuiltInRegistries.FLUID.getKey(fluid).toString())"));
        assertTrue(lava.contains("WorldSimulatorExtraRecipes.LAVA_RENEWAL_INPUT_MB"));
        assertTrue(lava.contains("FluidOutput.perBatch(Fluids.LAVA, WorldSimulatorExtraRecipes.LAVA_RENEWAL_OUTPUT_MB)"));
        assertTrue(lava.contains("ItemStack.EMPTY, null"));
        assertFalse(lava.contains("Requirement.fuel("));
        assertTrue(catalog.contains("int fluidInputAmount, int fluidOutputAmount, ItemStack output"));
        assertTrue(catalog.contains("entry.fluidOutput == null ? 0 : entry.fluidOutput.amount()"));
        for (String plugin : List.of("client/WorldSimulatorJeiPlugin.java", "client/WorldSimulatorEmiPlugin.java")) {
            String source = read(plugin);
            assertTrue(source.contains("recipe.fluidOutputAmount()"), plugin);
            assertFalse(source.contains("addFluidStack(fluid, 1000)"), plugin);
            assertFalse(source.contains("EmiStack.of(fluid, 1000)"), plugin);
        }
        String jei = read("client/WorldSimulatorJeiPlugin.java");
        assertTrue(jei.contains("int fluidOutputAmount = Math.max(1, recipe.fluidOutputAmount());"));
        assertTrue(jei.contains("slot.setFluidRenderer(fluidOutputAmount, false, 16, 16);"));
        assertTrue(jei.contains("slot.addFluidStack(fluid, fluidOutputAmount)"));
        String emi = read("client/WorldSimulatorEmiPlugin.java");
        assertTrue(emi.contains("int fluidOutputAmount = Math.max(1, recipe.fluidOutputAmount());"));
        assertTrue(emi.contains("EmiStack.of(fluid, fluidOutputAmount)"));
    }
}
