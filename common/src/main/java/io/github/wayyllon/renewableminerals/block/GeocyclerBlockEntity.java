package io.github.wayyllon.renewableminerals.block;

import io.github.wayyllon.renewableminerals.menu.GeocyclerMenu;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingAdditive;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipe;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipes;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import org.jspecify.annotations.Nullable;

public class GeocyclerBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_ADDITIVE = 1;
    public static final int SLOT_FUEL = 2;
    public static final int SLOT_OUTPUT = 3;
    public static final int SLOT_COUNT = 4;

    public static final int DATA_LIT_TIME = 0;
    public static final int DATA_LIT_DURATION = 1;
    public static final int DATA_PROGRESS = 2;
    public static final int DATA_TOTAL_TIME = 3;
    public static final int DATA_CHARGE_USES = 4;
    public static final int DATA_CHARGE_MAX = 5;
    public static final int DATA_SELECTED_RECIPE = 6;
    public static final int DATA_ACTIVE_RECIPE = 7;
    public static final int DATA_STATUS = 8;
    /** Raw item-registry id of the stored charge's item (0 = air when there is no charge); used for the gauge tooltip. */
    public static final int DATA_CHARGE_ITEM = 9;
    public static final int DATA_COUNT = 10;

    private static final int[] SLOTS_TOP = {SLOT_INPUT};
    private static final int[] SLOTS_BOTTOM = {SLOT_OUTPUT, SLOT_ADDITIVE, SLOT_FUEL};
    private static final int[] SLOTS_BACK = {SLOT_FUEL};
    private static final int[] SLOTS_SIDE = {SLOT_ADDITIVE};
    private static final int[] SLOTS_NONE = {};

    // Keys of state that must not travel with an item (pick-block with data, loot copy functions).
    private static final String KEY_LIT_TIME = "lit_time_remaining";
    private static final String KEY_LIT_DURATION = "lit_total_time";
    private static final String KEY_PROGRESS = "progress";
    private static final String KEY_TOTAL_TIME = "total_time";
    private static final String KEY_CHARGE_ITEM = "charge_item";
    private static final String KEY_CHARGE_USES = "charge_uses";
    private static final String KEY_CHARGE_MAX = "charge_max";
    private static final String KEY_SELECTED_RECIPE = "selected_recipe";

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private int litTime;
    private int litDuration;
    private int progress;
    private int totalTime = GeocyclingRecipe.DEFAULT_PROCESSING_TIME;
    private ItemStack chargeItem = ItemStack.EMPTY;
    private int chargeUses;
    private int chargeMax;
    private @Nullable ResourceKey<Recipe<?>> selectedRecipe;
    private @Nullable ResourceKey<Recipe<?>> progressRecipe;
    private GeocyclerStatus status = GeocyclerStatus.NO_INPUT;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int id) {
            GeocyclerBlockEntity be = GeocyclerBlockEntity.this;
            return switch (id) {
                case DATA_LIT_TIME -> be.litTime;
                case DATA_LIT_DURATION -> be.litDuration;
                case DATA_PROGRESS -> be.progress;
                case DATA_TOTAL_TIME -> be.totalTime;
                case DATA_CHARGE_USES -> be.chargeUses;
                case DATA_CHARGE_MAX -> be.chargeMax;
                case DATA_SELECTED_RECIPE -> GeocyclingRecipes.indexOf(be.level, be.getSelectedRecipeHolder());
                case DATA_ACTIVE_RECIPE -> GeocyclingRecipes.indexOf(be.level, be.resolveRecipe());
                case DATA_STATUS -> be.status.ordinal();
                case DATA_CHARGE_ITEM -> BuiltInRegistries.ITEM.getId(be.chargeItem.getItem());
                default -> 0;
            };
        }

        @Override
        public void set(int id, int value) {
            // Server-side values are authoritative; the client uses its own SimpleContainerData.
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public GeocyclerBlockEntity(BlockPos pos, BlockState state) {
        super(RMContent.GEOCYCLER_BLOCK_ENTITY, pos, state);
    }

    // ---------------------------------------------------------------- ticking

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, GeocyclerBlockEntity be) {
        boolean changed = false;
        boolean wasLit = be.litTime > 0;
        if (wasLit) {
            be.litTime--;
        }

        RecipeHolder<GeocyclingRecipe> recipe = be.resolveRecipe();
        GeocyclerStatus newStatus = be.idleStatus();
        if (recipe != null) {
            if (be.progressRecipe != null && !be.progressRecipe.equals(recipe.id())) {
                be.progress = 0;
            }
            be.progressRecipe = recipe.id();
            newStatus = be.checkCanProcess(recipe.value());
        }

        if (recipe != null && newStatus == GeocyclerStatus.RUNNING) {
            if (be.litTime <= 0) {
                ItemStack fuel = be.items.get(SLOT_FUEL);
                int burn = be.getBurnDuration(level, fuel);
                if (burn > 0) {
                    be.litTime = burn;
                    be.litDuration = burn;
                    consumeFuel(level, pos, be.items, fuel);
                    changed = true;
                } else {
                    newStatus = GeocyclerStatus.NO_FUEL;
                    be.progress = Math.max(0, be.progress - 2);
                }
            }

            if (be.litTime > 0) {
                GeocyclingRecipe value = recipe.value();
                if (be.loadChargeIfNeeded(value)) {
                    changed = true;
                }
                be.totalTime = value.processingTime();
                be.progress++;
                if (be.progress >= be.totalTime) {
                    be.progress = 0;
                    be.finishOperation(value);
                    changed = true;
                }
            }
        } else if (be.litTime > 0) {
            be.progress = 0;
        } else if (be.progress > 0) {
            be.progress = Math.max(0, be.progress - 2);
        }

        if (newStatus != be.status) {
            be.status = newStatus;
        }

        boolean isLit = be.litTime > 0;
        if (wasLit != isLit) {
            changed = true;
            state = state.setValue(GeocyclerBlock.LIT, isLit);
            level.setBlock(pos, state, 3);
        }

        if (changed) {
            setChanged(level, pos, state);
        }
    }

    private GeocyclerStatus idleStatus() {
        ItemStack input = this.items.get(SLOT_INPUT);
        if (input.isEmpty()) {
            return GeocyclerStatus.NO_INPUT;
        }
        int valid = GeocyclingRecipes.validFor(this.level, input).size();
        return valid == 0 ? GeocyclerStatus.NO_RECIPE : GeocyclerStatus.SELECT_RECIPE;
    }

    /**
     * The recipe the machine would run: the selected one if it accepts the current input; otherwise the only valid
     * recipe for the input, if there is exactly one; otherwise none.
     */
    public @Nullable RecipeHolder<GeocyclingRecipe> resolveRecipe() {
        ItemStack input = this.items.get(SLOT_INPUT);
        if (input.isEmpty() || this.level == null) {
            return null;
        }
        RecipeHolder<GeocyclingRecipe> selected = this.getSelectedRecipeHolder();
        if (selected != null && selected.value().matchesInput(input)) {
            return selected;
        }
        List<RecipeHolder<GeocyclingRecipe>> valid = GeocyclingRecipes.validFor(this.level, input);
        return valid.size() == 1 ? valid.getFirst() : null;
    }

    public @Nullable RecipeHolder<GeocyclingRecipe> getSelectedRecipeHolder() {
        if (this.selectedRecipe == null || this.level == null) {
            return null;
        }
        for (RecipeHolder<GeocyclingRecipe> holder : GeocyclingRecipes.all(this.level)) {
            if (holder.id().equals(this.selectedRecipe)) {
                return holder;
            }
        }
        return null;
    }

    private GeocyclerStatus checkCanProcess(GeocyclingRecipe recipe) {
        ItemStack result = recipe.resultStack();
        if (!canMerge(this.items.get(SLOT_OUTPUT), result, this.getMaxStackSize())) {
            return GeocyclerStatus.OUTPUT_BLOCKED;
        }
        Optional<GeocyclingAdditive> additive = recipe.additive();
        if (additive.isPresent() && !this.hasUsableCharge(additive.get())) {
            GeocyclingAdditive a = additive.get();
            ItemStack slot = this.items.get(SLOT_ADDITIVE);
            if (!a.test(slot) || slot.getCount() < a.count()) {
                return GeocyclerStatus.NO_ADDITIVE;
            }
            // The remainder replaces the consumed additive in its slot, so that slot has to end up empty.
            if (a.remainder().isPresent() && slot.getCount() != a.count()) {
                return GeocyclerStatus.ADDITIVE_BLOCKED;
            }
        }
        return GeocyclerStatus.RUNNING;
    }

    private boolean hasUsableCharge(GeocyclingAdditive additive) {
        return this.chargeUses > 0 && additive.test(this.chargeItem);
    }

    /** Loads a new charge from the additive slot if the recipe needs one and none usable is stored. */
    private boolean loadChargeIfNeeded(GeocyclingRecipe recipe) {
        Optional<GeocyclingAdditive> optional = recipe.additive();
        if (optional.isEmpty() || this.hasUsableCharge(optional.get())) {
            return false;
        }
        GeocyclingAdditive additive = optional.get();
        ItemStack slot = this.items.get(SLOT_ADDITIVE);
        // checkCanProcess guarantees there are enough items, and exactly `count` of them if there is a remainder.
        this.chargeItem = slot.copyWithCount(1);
        slot.shrink(additive.count());
        this.chargeUses = additive.uses();
        this.chargeMax = additive.uses();
        if (additive.remainder().isPresent() && slot.isEmpty()) {
            // Like a lava bucket in a furnace: the empty container stays in the slot it came from.
            this.items.set(SLOT_ADDITIVE, additive.remainder().get().create());
        }
        return true;
    }

    private void finishOperation(GeocyclingRecipe recipe) {
        ItemStack result = recipe.resultStack();
        ItemStack output = this.items.get(SLOT_OUTPUT);
        if (output.isEmpty()) {
            this.items.set(SLOT_OUTPUT, result);
        } else {
            output.grow(result.getCount());
        }
        this.items.get(SLOT_INPUT).shrink(1);
        if (recipe.additive().isPresent()) {
            this.chargeUses--;
            if (this.chargeUses <= 0) {
                this.clearCharge();
            }
        }
    }

    private void clearCharge() {
        this.chargeItem = ItemStack.EMPTY;
        this.chargeUses = 0;
        this.chargeMax = 0;
    }

    private static boolean canMerge(ItemStack existing, ItemStack incoming, int containerMax) {
        if (incoming.isEmpty() || existing.isEmpty()) {
            return true;
        }
        if (!ItemStack.isSameItemSameComponents(existing, incoming)) {
            return false;
        }
        return existing.getCount() + incoming.getCount() <= Math.min(containerMax, existing.getMaxStackSize());
    }

    private static void consumeFuel(ServerLevel level, BlockPos pos, NonNullList<ItemStack> items, ItemStack fuel) {
        Item fuelItem = fuel.getItem();
        ItemStackTemplate remainder = fuelItem.getCraftingRemainder();
        ItemStack newFuel = fuel;
        fuel.shrink(1);
        if (remainder != null) {
            if (fuel.isEmpty()) {
                newFuel = remainder.create();
            } else {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), remainder.create());
            }
        }
        items.set(SLOT_FUEL, newFuel);
    }

    /** Burn time from vanilla's {@code minecraft:cooking_fuel} item component (data-driven since 26.3). */
    protected int getBurnDuration(ServerLevel level, ItemStack fuel) {
        if (fuel.isEmpty()) {
            return 0;
        }
        return ResolvableInt.getFromItem(fuel, DataComponents.COOKING_FUEL, CookingFuel::burnTime, this.getLootContext(level), 0);
    }

    public static boolean isFuel(ItemStack stack) {
        return stack.has(DataComponents.COOKING_FUEL);
    }

    // ---------------------------------------------------------------- recipe selection

    /** Selects a recipe by its global index. Returns false if it is not valid for the current input. */
    public boolean selectRecipe(int index) {
        RecipeHolder<GeocyclingRecipe> holder = GeocyclingRecipes.byIndex(this.level, index);
        if (holder == null || !holder.value().matchesInput(this.items.get(SLOT_INPUT))) {
            return false;
        }
        if (!holder.id().equals(this.selectedRecipe)) {
            this.selectedRecipe = holder.id();
            this.progress = 0;
            this.setChanged();
        }
        return true;
    }

    public @Nullable ResourceKey<Recipe<?>> getSelectedRecipe() {
        return this.selectedRecipe;
    }

    // ---------------------------------------------------------------- accessors (also used by game tests)

    public int getChargeUses() {
        return this.chargeUses;
    }

    public int getChargeMax() {
        return this.chargeMax;
    }

    public ItemStack getChargeItem() {
        return this.chargeItem;
    }

    public int getLitTime() {
        return this.litTime;
    }

    public int getProgress() {
        return this.progress;
    }

    public GeocyclerStatus getStatus() {
        return this.status;
    }

    public int getComparatorSignal() {
        ItemStack input = this.items.get(SLOT_INPUT);
        if (input.isEmpty()) {
            return 0;
        }
        float fullness = (float) input.getCount() / Math.min(this.getMaxStackSize(), input.getMaxStackSize());
        return Math.min(15, 1 + (int) Math.floor(fullness * 14.0F));
    }

    // ---------------------------------------------------------------- persistence

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, this.items);
        this.litTime = input.getIntOr(KEY_LIT_TIME, 0);
        this.litDuration = input.getIntOr(KEY_LIT_DURATION, 0);
        this.progress = input.getIntOr(KEY_PROGRESS, 0);
        this.totalTime = input.getIntOr(KEY_TOTAL_TIME, GeocyclingRecipe.DEFAULT_PROCESSING_TIME);
        this.chargeItem = input.read(KEY_CHARGE_ITEM, ItemStack.CODEC).orElse(ItemStack.EMPTY);
        this.chargeUses = input.getIntOr(KEY_CHARGE_USES, 0);
        this.chargeMax = input.getIntOr(KEY_CHARGE_MAX, 0);
        this.selectedRecipe = input.read(KEY_SELECTED_RECIPE, Recipe.KEY_CODEC).orElse(null);
        if (this.chargeItem.isEmpty()) {
            this.clearCharge();
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items);
        output.putInt(KEY_LIT_TIME, this.litTime);
        output.putInt(KEY_LIT_DURATION, this.litDuration);
        output.putInt(KEY_PROGRESS, this.progress);
        output.putInt(KEY_TOTAL_TIME, this.totalTime);
        output.storeNullable(KEY_CHARGE_ITEM, ItemStack.CODEC, this.chargeItem.isEmpty() ? null : this.chargeItem);
        output.putInt(KEY_CHARGE_USES, this.chargeUses);
        output.putInt(KEY_CHARGE_MAX, this.chargeMax);
        output.storeNullable(KEY_SELECTED_RECIPE, Recipe.KEY_CODEC, this.selectedRecipe);
    }

    /** Strips all machine state (including the recipe selection) when the block entity's data is copied onto an item (e.g. creative pick-block). */
    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard(KEY_LIT_TIME);
        output.discard(KEY_LIT_DURATION);
        output.discard(KEY_PROGRESS);
        output.discard(KEY_TOTAL_TIME);
        output.discard(KEY_CHARGE_ITEM);
        output.discard(KEY_CHARGE_USES);
        output.discard(KEY_CHARGE_MAX);
        output.discard(KEY_SELECTED_RECIPE);
    }

    // ---------------------------------------------------------------- container

    @Override
    protected Component getDefaultName() {
        return Component.translatable("container.renewable_minerals.geocycler");
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new GeocyclerMenu(containerId, inventory, this, this.dataAccess);
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        ItemStack old = this.items.get(slot);
        boolean same = !stack.isEmpty() && ItemStack.isSameItemSameComponents(old, stack);
        super.setItem(slot, stack);
        if (slot == SLOT_INPUT && !same) {
            this.progress = 0;
        }
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case SLOT_INPUT -> GeocyclingRecipes.isInput(this.level, stack);
            case SLOT_ADDITIVE -> GeocyclingRecipes.isAdditive(this.level, stack);
            case SLOT_FUEL -> isFuel(stack);
            default -> false;
        };
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.UP) {
            return SLOTS_TOP;
        }
        if (side == Direction.DOWN) {
            return SLOTS_BOTTOM;
        }
        Direction facing = this.getBlockState().getValue(GeocyclerBlock.FACING);
        if (side == facing) {
            return SLOTS_NONE;
        }
        if (side == facing.getOpposite()) {
            return SLOTS_BACK;
        }
        return SLOTS_SIDE;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (side == null) {
            return this.canPlaceItem(slot, stack);
        }
        for (int allowed : this.getSlotsForFace(side)) {
            if (allowed == slot) {
                return side != Direction.DOWN && this.canPlaceItem(slot, stack);
            }
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (side != Direction.DOWN) {
            return false;
        }
        return switch (slot) {
            case SLOT_OUTPUT -> true;
            // Leftovers such as empty buckets, but never a usable additive
            case SLOT_ADDITIVE -> !GeocyclingRecipes.isAdditive(this.level, stack);
            case SLOT_FUEL -> stack.is(ItemTags.FURNACE_FUEL_BOTTOM_TAKEABLE);
            default -> false;
        };
    }
}
