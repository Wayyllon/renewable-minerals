package io.github.wayyllon.renewableminerals.gametest;

import io.github.wayyllon.renewableminerals.block.GeocyclerBlockEntity;
import io.github.wayyllon.renewableminerals.block.GeocyclerStatus;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipe;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipes;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Loader-independent game test bodies. Each loader's gametest source set registers these with its own test
 * framework glue. The machine is ticked synchronously so the tests are fast and deterministic.
 */
public final class GeocyclerTests {
    public static final List<String> SHIPPED_RECIPES = List.of(
            "cobblestone_to_gravel", "cobblestone_to_andesite", "cobblestone_to_diorite", "cobblestone_to_granite",
            "cobblestone_to_cobbled_deepslate", "gravel_to_sand", "gravel_to_dirt", "sand_to_red_sand", "sand_to_clay",
            "red_sand_to_clay", "diorite_to_calcite", "calcite_to_dripstone_block", "cobbled_deepslate_to_tuff",
            "basalt_to_blackstone", "basalt_to_sulfur", "sulfur_to_cinnabar", "blackstone_to_netherrack",
            "blackstone_to_gilded_blackstone", "netherrack_to_soul_soil", "soul_soil_to_soul_sand");

    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put("recipes_parse", GeocyclerTests::recipesParse);
        TESTS.put("water_charge_lasts_four_operations", GeocyclerTests::waterChargeLastsFourOperations);
        TESTS.put("gilded_blackstone_consumes_four_nuggets", GeocyclerTests::gildedBlackstoneConsumesFourNuggets);
        TESTS.put("stalls_without_additive", GeocyclerTests::stallsWithoutAdditive);
        TESTS.put("breaking_loses_charge", GeocyclerTests::breakingLosesCharge);
    }

    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private GeocyclerTests() {
    }

    // ---------------------------------------------------------------- tests

    public static void recipesParse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (String name : SHIPPED_RECIPES) {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, RMContent.id("geocycling/" + name));
            RecipeHolder<?> holder = level.recipeAccess().byKey(key).orElse(null);
            check(helper, holder != null, "recipe " + key.identifier() + " did not load");
            check(helper, holder.value() instanceof GeocyclingRecipe, "recipe " + key.identifier() + " has wrong type");
            GeocyclingRecipe recipe = (GeocyclingRecipe) holder.value();
            check(helper, recipe.processingTime() == 200, name + ": processing_time != 200");
            check(helper, recipe.resultStack().getCount() == 1, name + ": result count != 1");
        }
        check(helper, GeocyclingRecipes.all(level).size() == SHIPPED_RECIPES.size(),
                "expected " + SHIPPED_RECIPES.size() + " geocycling recipes, found " + GeocyclingRecipes.all(level).size());
        ResourceKey<Recipe<?>> crafting = ResourceKey.create(Registries.RECIPE, RMContent.id("geocycler"));
        check(helper, level.recipeAccess().byKey(crafting).isPresent(), "geocycler crafting recipe did not load");

        // Water-bottle additive matches only potions whose contents are water
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        ItemStack awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD);
        check(helper, GeocyclingRecipes.isAdditive(level, water), "water bottle is not accepted as additive");
        check(helper, !GeocyclingRecipes.isAdditive(level, awkward), "awkward potion must not be accepted as additive");
        helper.succeed();
    }

    public static void waterChargeLastsFourOperations(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 6));
        // Potions don't stack, so one bottle at a time
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL_BLOCK));
        select(helper, be, "gravel_to_dirt");

        tick(helper, be, 1);
        check(helper, be.getChargeUses() == 4 && be.getChargeMax() == 4, "charge should be 4/4 after first op starts, was " + be.getChargeUses());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).isEmpty(), "the water bottle should be consumed");
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_BYPRODUCT), Items.GLASS_BOTTLE, 1, "byproduct after load");

        tick(helper, be, 4 * 200 - 1);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.DIRT, 4, "output after 4 ops");
        check(helper, be.getChargeUses() == 0, "charge should be used up after 4 ops, was " + be.getChargeUses());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).getCount() == 1, "second bottle must not be touched during the first 4 ops");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_BYPRODUCT), Items.GLASS_BOTTLE, 1, "byproduct after 4 ops");

        tick(helper, be, 1);
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).isEmpty(), "5th op should load the second bottle");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_BYPRODUCT), Items.GLASS_BOTTLE, 2, "byproduct after 5th op starts");
        check(helper, be.getChargeUses() == 4, "fresh charge expected");
        helper.succeed();
    }

    public static void gildedBlackstoneConsumesFourNuggets(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.BLACKSTONE, 3));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.GOLD_NUGGET, 10));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL_BLOCK));
        select(helper, be, "blackstone_to_gilded_blackstone");

        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.GILDED_BLACKSTONE, 1, "after op 1");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).getCount() == 6, "4 nuggets per op (op 1)");
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.GILDED_BLACKSTONE, 2, "after op 2");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).getCount() == 2, "4 nuggets per op (op 2)");
        // Only 2 nuggets left: must stall, not fall back to blackstone -> netherrack
        tick(helper, be, 300);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.GILDED_BLACKSTONE, 2, "after stall");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT).getCount() == 1, "input must not be consumed while stalled");
        check(helper, be.getStatus() == GeocyclerStatus.NO_ADDITIVE, "status should be NO_ADDITIVE, was " + be.getStatus());
        helper.succeed();
    }

    public static void stallsWithoutAdditive(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 4));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 3));

        // Two recipes accept gravel and none is selected: idle
        tick(helper, be, 50);
        check(helper, be.getStatus() == GeocyclerStatus.SELECT_RECIPE, "expected SELECT_RECIPE, was " + be.getStatus());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL).getCount() == 3, "fuel must not burn without work");

        // Select the water recipe without any water: must stall, not switch to gravel -> sand
        select(helper, be, "gravel_to_dirt");
        tick(helper, be, 400);
        check(helper, be.getStatus() == GeocyclerStatus.NO_ADDITIVE, "expected NO_ADDITIVE, was " + be.getStatus());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT).isEmpty(), "nothing may be produced while stalled");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT).getCount() == 4, "input must not be consumed");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL).getCount() == 3, "fuel must not burn while stalled");
        check(helper, be.getLitTime() == 0, "machine must not light while stalled");

        // A single-recipe input runs automatically
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.SOUL_SOIL, 1));
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.SOUL_SAND, 1, "auto-selected single recipe");
        helper.succeed();
    }

    public static void breakingLosesCharge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.NETHERRACK, 4));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL_BLOCK));
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.SOUL_SOIL, 1, "first op");
        check(helper, be.getChargeUses() == 3, "charge should be 3/4, was " + be.getChargeUses());

        // Persists through save/load (chunk unload / restart)
        CompoundTag saved = be.saveWithFullMetadata(level.registryAccess());
        BlockPos abs = helper.absolutePos(POS);
        BlockEntity reloaded = BlockEntity.loadStatic(abs, level.getBlockState(abs), saved, level.registryAccess());
        check(helper, reloaded instanceof GeocyclerBlockEntity g && g.getChargeUses() == 3 && g.getLitTime() > 0,
                "charge and burn time must persist in block entity data");

        // Creative pick-block (data copy) must not carry charge or burn time
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        be.saveCustomOnly(output);
        be.removeComponentsFromTag(output);
        CompoundTag picked = output.buildResult();
        check(helper, !picked.contains("charge_uses") && !picked.contains("charge_item") && !picked.contains("lit_time_remaining"),
                "pick-block data must not contain charge/burn state: " + picked);

        // Drops: the block item carries no block entity data
        BlockState state = level.getBlockState(abs);
        List<ItemStack> drops = Block.getDrops(state, level, abs, be);
        check(helper, drops.size() == 1 && drops.getFirst().is(RMContent.GEOCYCLER_ITEM), "block should drop itself: " + drops);
        check(helper, !drops.getFirst().has(DataComponents.BLOCK_ENTITY_DATA), "dropped item must not carry block entity data");

        // Break and re-place: fresh machine, no charge
        helper.destroyBlock(POS);
        GeocyclerBlockEntity replaced = place(helper);
        check(helper, replaced != be, "expected a new block entity");
        check(helper, replaced.getChargeUses() == 0 && replaced.getChargeItem().isEmpty() && replaced.getLitTime() == 0,
                "re-placed machine must have no charge or burn time");
        helper.succeed();
    }

    // ---------------------------------------------------------------- helpers

    private static GeocyclerBlockEntity place(GameTestHelper helper) {
        helper.setBlock(POS, RMContent.GEOCYCLER);
        return helper.getBlockEntity(POS, GeocyclerBlockEntity.class);
    }

    private static void select(GameTestHelper helper, GeocyclerBlockEntity be, String name) {
        ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, RMContent.id("geocycling/" + name));
        List<RecipeHolder<GeocyclingRecipe>> all = GeocyclingRecipes.all(helper.getLevel());
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id().equals(key)) {
                check(helper, be.selectRecipe(i), "could not select " + name);
                return;
            }
        }
        throw helper.assertionException(Component.literal("recipe " + name + " not found"));
    }

    private static void tick(GameTestHelper helper, GeocyclerBlockEntity be, int ticks) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = be.getBlockPos();
        for (int i = 0; i < ticks; i++) {
            GeocyclerBlockEntity.serverTick(level, pos, level.getBlockState(pos), be);
        }
    }

    private static void checkStack(GameTestHelper helper, ItemStack stack, net.minecraft.world.item.Item item, int count, String what) {
        check(helper, stack.is(item) && stack.getCount() == count, what + ": expected " + count + "x " + item + " but was " + stack);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, Component.literal(message));
    }
}
