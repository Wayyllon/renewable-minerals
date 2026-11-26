package io.github.wayyllon.renewableminerals.menu;

import io.github.wayyllon.renewableminerals.block.GeocyclerBlockEntity;
import io.github.wayyllon.renewableminerals.block.GeocyclerStatus;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipe;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipes;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class GeocyclerMenu extends AbstractContainerMenu {
    // Slot positions (also used by the screen to draw slot frames and to place the plus, arrow, flame and gauge).
    // Layout: [input] + [additive] on the top row; the arrow runs down from the input to the output; the fuel slot
    // (flame above it) sits under the additive, beside the output.
    public static final int INPUT_X = 8, INPUT_Y = 20;
    public static final int ADDITIVE_X = 38, ADDITIVE_Y = 20;
    public static final int OUTPUT_X = 8, OUTPUT_Y = 65;
    public static final int FUEL_X = 38, FUEL_Y = 65;
    public static final int INVENTORY_Y = 108;

    private static final int INV_START = GeocyclerBlockEntity.SLOT_COUNT;
    private static final int HOTBAR_START = INV_START + 27;
    private static final int INV_END = HOTBAR_START + 9;

    private final Container container;
    private final ContainerData data;
    private final Level level;

    public GeocyclerMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(GeocyclerBlockEntity.SLOT_COUNT), new SimpleContainerData(GeocyclerBlockEntity.DATA_COUNT));
    }

    public GeocyclerMenu(int containerId, Inventory inventory, Container container, ContainerData data) {
        super(RMContent.GEOCYCLER_MENU, containerId);
        checkContainerSize(container, GeocyclerBlockEntity.SLOT_COUNT);
        checkContainerDataCount(data, GeocyclerBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.level = inventory.player.level();
        container.startOpen(inventory.player);

        this.addSlot(new FilteredSlot(container, GeocyclerBlockEntity.SLOT_INPUT, INPUT_X, INPUT_Y,
                stack -> GeocyclingRecipes.isInput(this.level, stack)));
        this.addSlot(new FilteredSlot(container, GeocyclerBlockEntity.SLOT_ADDITIVE, ADDITIVE_X, ADDITIVE_Y,
                stack -> GeocyclingRecipes.isAdditive(this.level, stack)));
        this.addSlot(new FilteredSlot(container, GeocyclerBlockEntity.SLOT_FUEL, FUEL_X, FUEL_Y, GeocyclerBlockEntity::isFuel));
        this.addSlot(new FilteredSlot(container, GeocyclerBlockEntity.SLOT_OUTPUT, OUTPUT_X, OUTPUT_Y, stack -> false));
        this.addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        this.addDataSlots(data);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.stopOpen(player);
    }

    @Override
    public boolean clickMenuButton(Player player, int buttonId) {
        if (this.container instanceof GeocyclerBlockEntity be) {
            return be.selectRecipe(buttonId);
        }
        RecipeHolder<GeocyclingRecipe> holder = GeocyclingRecipes.byIndex(this.level, buttonId);
        return holder != null && holder.value().matchesInput(this.getInputStack());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(slotIndex);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        copy = stack.copy();
        if (slotIndex < INV_START) {
            boolean output = slotIndex == GeocyclerBlockEntity.SLOT_OUTPUT;
            if (!this.moveItemStackTo(stack, INV_START, INV_END, output)) {
                return ItemStack.EMPTY;
            }
            if (output) {
                slot.onQuickCraft(stack, copy);
            }
        } else if (GeocyclingRecipes.isInput(this.level, stack)
                && this.moveItemStackTo(stack, GeocyclerBlockEntity.SLOT_INPUT, GeocyclerBlockEntity.SLOT_INPUT + 1, false)) {
            // moved to input
        } else if (GeocyclingRecipes.isAdditive(this.level, stack)
                && this.moveItemStackTo(stack, GeocyclerBlockEntity.SLOT_ADDITIVE, GeocyclerBlockEntity.SLOT_ADDITIVE + 1, false)) {
            // moved to additive
        } else if (GeocyclerBlockEntity.isFuel(stack)
                && this.moveItemStackTo(stack, GeocyclerBlockEntity.SLOT_FUEL, GeocyclerBlockEntity.SLOT_FUEL + 1, false)) {
            // moved to fuel
        } else if (slotIndex < HOTBAR_START) {
            if (!this.moveItemStackTo(stack, HOTBAR_START, INV_END, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, INV_START, HOTBAR_START, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }

    // ---------------------------------------------------------------- screen helpers

    public Level getLevel() {
        return this.level;
    }

    public ItemStack getInputStack() {
        return this.container.getItem(GeocyclerBlockEntity.SLOT_INPUT);
    }

    /** Recipes valid for the item currently in the input slot, in global-index order. */
    public List<RecipeHolder<GeocyclingRecipe>> getVisibleRecipes() {
        return GeocyclingRecipes.validFor(this.level, this.getInputStack());
    }

    public int getRecipeIndex(RecipeHolder<GeocyclingRecipe> holder) {
        return GeocyclingRecipes.indexOf(this.level, holder);
    }

    public int getSelectedRecipeIndex() {
        return this.data.get(GeocyclerBlockEntity.DATA_SELECTED_RECIPE);
    }

    public int getActiveRecipeIndex() {
        return this.data.get(GeocyclerBlockEntity.DATA_ACTIVE_RECIPE);
    }

    public boolean isLit() {
        return this.data.get(GeocyclerBlockEntity.DATA_LIT_TIME) > 0;
    }

    public float getLitProgress() {
        int duration = this.data.get(GeocyclerBlockEntity.DATA_LIT_DURATION);
        if (duration == 0) {
            duration = 200;
        }
        return Mth.clamp((float) this.data.get(GeocyclerBlockEntity.DATA_LIT_TIME) / duration, 0.0F, 1.0F);
    }

    public float getProgress() {
        int current = this.data.get(GeocyclerBlockEntity.DATA_PROGRESS);
        int total = this.data.get(GeocyclerBlockEntity.DATA_TOTAL_TIME);
        return total != 0 && current != 0 ? Mth.clamp((float) current / total, 0.0F, 1.0F) : 0.0F;
    }

    public int getChargeUses() {
        return this.data.get(GeocyclerBlockEntity.DATA_CHARGE_USES);
    }

    public int getChargeMax() {
        return this.data.get(GeocyclerBlockEntity.DATA_CHARGE_MAX);
    }

    /** The item the stored charge was made from (empty when there is no charge). */
    public ItemStack getChargeItem() {
        Item item = BuiltInRegistries.ITEM.byId(this.data.get(GeocyclerBlockEntity.DATA_CHARGE_ITEM));
        return this.getChargeMax() > 0 ? new ItemStack(item) : ItemStack.EMPTY;
    }

    /** Fluid in the fuel tank (empty fluid when the tank is empty). */
    public Fluid getFuelTankFluid() {
        return this.tankFluid(GeocyclerBlockEntity.DATA_FUEL_FLUID, GeocyclerBlockEntity.DATA_FUEL_AMOUNT);
    }

    /** Fuel tank contents in millibuckets. */
    public int getFuelTankAmount() {
        return this.data.get(GeocyclerBlockEntity.DATA_FUEL_AMOUNT);
    }

    public Fluid getAdditiveTankFluid() {
        return this.tankFluid(GeocyclerBlockEntity.DATA_ADDITIVE_FLUID, GeocyclerBlockEntity.DATA_ADDITIVE_AMOUNT);
    }

    public int getAdditiveTankAmount() {
        return this.data.get(GeocyclerBlockEntity.DATA_ADDITIVE_AMOUNT);
    }

    private Fluid tankFluid(int fluidSlot, int amountSlot) {
        Fluid fluid = this.data.get(amountSlot) > 0 ? BuiltInRegistries.FLUID.byId(this.data.get(fluidSlot)) : null;
        return fluid == null ? Fluids.EMPTY : fluid;
    }

    public GeocyclerStatus getStatus() {
        return GeocyclerStatus.byId(this.data.get(GeocyclerBlockEntity.DATA_STATUS));
    }

    private static class FilteredSlot extends Slot {
        private final Predicate<ItemStack> filter;

        FilteredSlot(Container container, int slot, int x, int y, Predicate<ItemStack> filter) {
            super(container, slot, x, y);
            this.filter = filter;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.filter.test(stack);
        }
    }
}
