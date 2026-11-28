package io.github.wayyllon.renewableminerals.client;

import io.github.wayyllon.renewableminerals.block.GeocyclerFluidTank;
import io.github.wayyllon.renewableminerals.block.GeocyclerStatus;
import io.github.wayyllon.renewableminerals.menu.GeocyclerMenu;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingAdditive;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipe;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;

/**
 * Geocycler GUI.
 *
 * <p>Layout: {@code [input] + [additive] |gauge|} on the top row, a progress arrow running down from the input to the
 * output, the fuel slot (flame above it) under the additive beside the output, and the recipe grid filling the right
 * side with its scrollbar at the window's right edge.
 *
 * <p>The panel, slots, plus sign, arrow and charge gauge are drawn with plain fills (original pixel art, no texture
 * files). The flame is vanilla's: the unlit outline is blitted from the vanilla furnace GUI texture and the lit
 * {@code container/furnace/lit_progress} sprite is drawn over it, clipped to the remaining burn time. Those assets are
 * opaque (panel grey baked in), so they are never tinted. The stonecutter recipe-button and scroller sprites are also
 * referenced from vanilla.
 */
public class GeocyclerScreen extends AbstractContainerScreen<GeocyclerMenu> {
    private static final Identifier SCROLLER_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/scroller");
    private static final Identifier SCROLLER_DISABLED_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/scroller_disabled");
    private static final Identifier RECIPE_SELECTED_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/recipe_selected");
    private static final Identifier RECIPE_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/recipe_highlighted");
    private static final Identifier RECIPE_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/recipe");

    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = GeocyclerMenu.INVENTORY_Y + 82;

    // Plus sign between input and additive (8x8, 2px bars), vertically centred on the slot row
    private static final int PLUS_X = GeocyclerMenu.INPUT_X + 19;
    private static final int PLUS_Y = GeocyclerMenu.INPUT_Y + 4;
    private static final int PLUS_SIZE = 8;

    // Charge gauge: framed vertical bar right of the additive slot, same height as the slot frame
    public static final int GAUGE_X = GeocyclerMenu.ADDITIVE_X + 19;
    public static final int GAUGE_Y = GeocyclerMenu.ADDITIVE_Y - 1;
    public static final int GAUGE_W = 6;
    public static final int GAUGE_H = 18;
    private static final int GAUGE_INNER_H = GAUGE_H - 2;

    // Fuel-tank gauge: same size, right of the fuel slot (directly below the charge gauge)
    public static final int FUEL_GAUGE_X = GeocyclerMenu.FUEL_X + 19;
    public static final int FUEL_GAUGE_Y = GeocyclerMenu.FUEL_Y - 1;

    // Recipe grid, right of the left-hand machine area
    public static final int RECIPES_X = 67;
    public static final int RECIPES_Y = GeocyclerMenu.INPUT_Y;
    public static final int RECIPES_COLUMNS = 5;
    public static final int RECIPES_ROWS = 3;
    public static final int RECIPE_W = 16;
    public static final int RECIPE_H = 18;
    private static final int VISIBLE = RECIPES_COLUMNS * RECIPES_ROWS;

    // Scrollbar at the right edge (its frame lines up with the player inventory's right edge)
    private static final int SCROLLER_W = 12;
    private static final int SCROLLER_H = 15;
    private static final int SCROLLER_X = IMAGE_WIDTH - 8 - SCROLLER_W;
    private static final int SCROLLER_Y = RECIPES_Y;
    private static final int SCROLL_AREA_H = RECIPES_ROWS * RECIPE_H;

    // Downward progress arrow from the input slot to the output slot
    private static final int ARROW_W = 15;
    private static final int ARROW_SHAFT_H = 14;
    private static final int ARROW_HEAD_H = 8;
    private static final int ARROW_H = ARROW_SHAFT_H + ARROW_HEAD_H;
    private static final int ARROW_SHAFT_HALF = 2; // shaft is 5 px wide
    private static final int ARROW_X = GeocyclerMenu.INPUT_X;
    private static final int ARROW_Y = GeocyclerMenu.INPUT_Y + 19;

    // Flame above the fuel slot
    private static final int FLAME_X = GeocyclerMenu.FUEL_X;
    private static final int FLAME_Y = GeocyclerMenu.FUEL_Y - 17;
    private static final int FLAME_SIZE = 14;
    /** Vanilla furnace GUI texture; its (56,36) 14x14 region holds the unlit flame outline. */
    private static final Identifier FURNACE_TEXTURE = Identifier.withDefaultNamespace("textures/gui/container/furnace.png");
    private static final Identifier LIT_PROGRESS_SPRITE = Identifier.withDefaultNamespace("container/furnace/lit_progress");

    private static final int STATUS_Y = GeocyclerMenu.OUTPUT_Y + 20;

    private static final int COLOR_PANEL = 0xFFC6C6C6;
    private static final int COLOR_LIGHT = 0xFFFFFFFF;
    private static final int COLOR_DARK = 0xFF555555;
    private static final int COLOR_SLOT_DARK = 0xFF373737;
    private static final int COLOR_SLOT = 0xFF8B8B8B;
    private static final int COLOR_EMPTY = 0xFF8B8B8B;
    private static final int COLOR_ARROW_FULL = 0xFFFFFFFF;
    private static final int COLOR_ARROW_SHADE = 0xFF686868;
    private static final int COLOR_PLUS = 0xFF555555;
    private static final int COLOR_CHARGE = 0xFF3F76E4;
    private static final int COLOR_CHARGE_HI = 0xFF6F9BF0;
    private static final int COLOR_STALL = 0xFFAA2222;
    // Tank gauge fill: lava orange and vanilla's default water tint (the same blue as the charge gauge)
    private static final int COLOR_LAVA = 0xFFE8670F;
    private static final int COLOR_LAVA_HI = 0xFFFFA43A;
    private static final int COLOR_WATER = COLOR_CHARGE;
    private static final int COLOR_WATER_HI = COLOR_CHARGE_HI;

    private float scrollOffs;
    private boolean scrolling;
    private int startIndex;
    private ItemStack lastInput = ItemStack.EMPTY;

    public GeocyclerScreen(GeocyclerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT);
        this.inventoryLabelY = GeocyclerMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        ItemStack input = this.menu.getInputStack();
        if (!ItemStack.isSameItemSameComponents(input, this.lastInput)) {
            this.lastInput = input.copy();
            this.scrollOffs = 0.0F;
            this.startIndex = 0;
        }
    }

    // ---------------------------------------------------------------- background

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        int x = this.leftPos;
        int y = this.topPos;
        drawPanel(graphics, x, y, this.imageWidth, this.imageHeight);

        for (Slot slot : this.menu.slots) {
            drawSlot(graphics, x + slot.x - 1, y + slot.y - 1);
        }

        // Plus sign between the input and the additive slot
        int px = x + PLUS_X;
        int py = y + PLUS_Y;
        int half = PLUS_SIZE / 2;
        graphics.fill(px + half - 1, py, px + half + 1, py + PLUS_SIZE, COLOR_PLUS);
        graphics.fill(px, py + half - 1, px + PLUS_SIZE, py + half + 1, COLOR_PLUS);

        this.drawChargeGauge(graphics, x + GAUGE_X, y + GAUGE_Y);
        drawTankGauge(graphics, x + FUEL_GAUGE_X, y + FUEL_GAUGE_Y, this.menu.getFuelTankFluid(), this.menu.getFuelTankAmount());
        this.drawFlame(graphics, x + FLAME_X, y + FLAME_Y);
        this.drawArrow(graphics, x + ARROW_X, y + ARROW_Y);

        // Recipe list frame and scroll track
        drawInset(graphics, x + RECIPES_X - 1, y + RECIPES_Y - 1, RECIPES_COLUMNS * RECIPE_W + 2, SCROLL_AREA_H + 2);
        drawInset(graphics, x + SCROLLER_X - 1, y + SCROLLER_Y - 1, SCROLLER_W + 2, SCROLL_AREA_H + 2);
        int scrollY = (int) ((SCROLL_AREA_H - SCROLLER_H) * this.scrollOffs);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, this.isScrollBarActive() ? SCROLLER_SPRITE : SCROLLER_DISABLED_SPRITE,
                x + SCROLLER_X, y + SCROLLER_Y + scrollY, SCROLLER_W, SCROLLER_H);

        this.extractRecipeButtons(graphics, mouseX, mouseY);
    }

    /** Framed vertical bar that fills from the bottom with remaining/max charge; empty (frame only) without charge. */
    private void drawChargeGauge(GuiGraphicsExtractor g, int gx, int gy) {
        drawInset(g, gx, gy, GAUGE_W, GAUGE_H);
        int max = this.menu.getChargeMax();
        int uses = this.menu.getChargeUses();
        if (max > 0 && uses > 0) {
            int h = Math.max(1, Math.round(GAUGE_INNER_H * Math.min(1.0F, (float) uses / max)));
            int bottom = gy + 1 + GAUGE_INNER_H;
            g.fill(gx + 1, bottom - h, gx + GAUGE_W - 1, bottom, COLOR_CHARGE);
            g.fill(gx + 1, bottom - h, gx + 2, bottom, COLOR_CHARGE_HI);
        }
    }

    /**
     * Framed vertical bar filled from the bottom with the tank's fill level, lava orange or water blue (other fluids: the
     * map colour of their block) with a lighter left edge; frame only when empty. Real fluid render colours are
     * loader-specific client APIs, so fixed colours keep this loader-neutral.
     */
    private static void drawTankGauge(GuiGraphicsExtractor g, int gx, int gy, Fluid fluid, int amountMb) {
        drawInset(g, gx, gy, GAUGE_W, GAUGE_H);
        if (fluid == Fluids.EMPTY || amountMb <= 0) {
            return;
        }
        int h = Math.max(1, Math.round(GAUGE_INNER_H * Math.min(1.0F, (float) amountMb / GeocyclerFluidTank.CAPACITY_MB)));
        int bottom = gy + 1 + GAUGE_INNER_H;
        int[] colors = gaugeColors(fluid);
        g.fill(gx + 1, bottom - h, gx + GAUGE_W - 1, bottom, colors[0]);
        g.fill(gx + 1, bottom - h, gx + 2, bottom, colors[1]);
    }

    /** Fill and highlight colour of a tank gauge for this fluid. */
    public static int[] gaugeColors(Fluid fluid) {
        if (fluid.defaultFluidState().is(FluidTags.LAVA)) {
            return new int[]{COLOR_LAVA, COLOR_LAVA_HI};
        }
        if (fluid.defaultFluidState().is(FluidTags.WATER)) {
            return new int[]{COLOR_WATER, COLOR_WATER_HI};
        }
        MapColor map = fluid.defaultFluidState().createLegacyBlock().getBlock().defaultMapColor();
        if (map == MapColor.NONE) {
            return new int[]{COLOR_WATER, COLOR_WATER_HI};
        }
        int color = map.calculateARGBColor(MapColor.Brightness.HIGH);
        return new int[]{color, ARGB.srgbLerp(0.35F, color, 0xFFFFFFFF)};
    }

    /**
     * Draws vanilla's furnace flame the way AbstractFurnaceScreen does: the unlit outline (a region of the vanilla
     * furnace GUI texture) first, then the lit sprite clipped to the remaining burn height on top. No tinting.
     */
    private void drawFlame(GuiGraphicsExtractor g, int fx, int fy) {
        g.fill(fx, fy, fx + FLAME_SIZE, fy + FLAME_SIZE, COLOR_PANEL);
        g.blit(RenderPipelines.GUI_TEXTURED, FURNACE_TEXTURE, fx, fy, 56.0F, 36.0F, FLAME_SIZE, FLAME_SIZE, 256, 256);
        if (this.menu.isLit()) {
            int lit = Mth.ceil(this.menu.getLitProgress() * 13.0F) + 1;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, LIT_PROGRESS_SPRITE, FLAME_SIZE, FLAME_SIZE, 0, FLAME_SIZE - lit,
                    fx, fy + FLAME_SIZE - lit, FLAME_SIZE, lit);
        }
    }

    /** Draws the downward arrow; rows from the top down to the progress level are filled white, the rest grey. */
    private void drawArrow(GuiGraphicsExtractor g, int ax, int ay) {
        int filled = Mth.ceil(this.menu.getProgress() * ARROW_H);
        int mid = ARROW_W / 2;
        for (int row = 0; row < ARROW_H; row++) {
            int halfWidth = row < ARROW_SHAFT_H ? ARROW_SHAFT_HALF : ARROW_HEAD_H - 1 - (row - ARROW_SHAFT_H);
            int x0 = ax + mid - halfWidth;
            int x1 = ax + mid + halfWidth + 1;
            if (row < filled) {
                g.fill(x0, ay + row, x1, ay + row + 1, COLOR_ARROW_FULL);
                // shade the lower-right edge like vanilla's progress arrow
                g.fill(x1 - 1, ay + row, x1, ay + row + 1, COLOR_ARROW_SHADE);
            } else {
                g.fill(x0, ay + row, x1, ay + row + 1, COLOR_EMPTY);
            }
        }
    }

    private static void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, COLOR_PANEL);
        g.fill(x + 1, y + 1, x + w - 2, y + 3, COLOR_LIGHT);
        g.fill(x + 1, y + 1, x + 3, y + h - 2, COLOR_LIGHT);
        g.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, COLOR_DARK);
        g.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, COLOR_DARK);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, COLOR_PANEL);
    }

    private static void drawSlot(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, COLOR_LIGHT);
        g.fill(x, y, x + 17, y + 17, COLOR_SLOT_DARK);
        g.fill(x + 1, y + 1, x + 17, y + 17, COLOR_SLOT);
    }

    private static void drawInset(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, COLOR_LIGHT);
        g.fill(x, y, x + w - 1, y + h - 1, COLOR_SLOT_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, COLOR_SLOT);
    }

    private void extractRecipeButtons(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        List<RecipeHolder<GeocyclingRecipe>> recipes = this.menu.getVisibleRecipes();
        int selected = this.menu.getSelectedRecipeIndex();
        int active = this.menu.getActiveRecipeIndex();
        for (int i = this.startIndex; i < this.startIndex + VISIBLE && i < recipes.size(); i++) {
            RecipeHolder<GeocyclingRecipe> holder = recipes.get(i);
            int global = this.menu.getRecipeIndex(holder);
            int bx = this.buttonX(i);
            int by = this.buttonY(i);
            boolean hovered = mouseX >= bx && mouseY >= by && mouseX < bx + RECIPE_W && mouseY < by + RECIPE_H;
            Identifier sprite;
            if (global == selected || (selected < 0 && global == active)) {
                sprite = RECIPE_SELECTED_SPRITE;
            } else if (hovered) {
                sprite = RECIPE_HIGHLIGHTED_SPRITE;
            } else {
                sprite = RECIPE_SPRITE;
            }
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, bx, by, RECIPE_W, RECIPE_H);
            graphics.item(holder.value().resultStack(), bx, by + 1);
            graphics.itemDecorations(this.font, holder.value().resultStack(), bx, by + 1);
            if (holder.value().additive().isPresent()) {
                // small marker in the corner: this recipe needs an additive
                graphics.fill(bx + 12, by + 2, bx + 15, by + 5, COLOR_CHARGE);
            }
        }
    }

    private int buttonX(int index) {
        return this.leftPos + RECIPES_X + (index - this.startIndex) % RECIPES_COLUMNS * RECIPE_W;
    }

    private int buttonY(int index) {
        return this.topPos + RECIPES_Y + (index - this.startIndex) / RECIPES_COLUMNS * RECIPE_H;
    }

    /** Fuel gauge tooltip, e.g. "Fuel tank: Lava 400 / 1000 mB" or "Fuel tank: Empty". */
    public Component fuelTankTooltip() {
        Fluid fluid = this.menu.getFuelTankFluid();
        int amount = this.menu.getFuelTankAmount();
        if (fluid == Fluids.EMPTY || amount <= 0) {
            return Component.translatable("container.renewable_minerals.geocycler.fuel_tank_empty");
        }
        return Component.translatable("container.renewable_minerals.geocycler.fuel_tank", fluidName(fluid), amount, GeocyclerFluidTank.CAPACITY_MB);
    }

    /** Additive tank line under the charge, e.g. "Tank: Water 250 / 1000 mB" or "Tank: Empty". */
    public Component additiveTankTooltip() {
        Fluid fluid = this.menu.getAdditiveTankFluid();
        int amount = this.menu.getAdditiveTankAmount();
        if (fluid == Fluids.EMPTY || amount <= 0) {
            return Component.translatable("container.renewable_minerals.geocycler.additive_tank_empty");
        }
        return Component.translatable("container.renewable_minerals.geocycler.additive_tank", fluidName(fluid), amount, GeocyclerFluidTank.CAPACITY_MB);
    }

    /** Charge gauge tooltip: the charge, then the additive tank. */
    public List<Component> chargeGaugeTooltip() {
        return List.of(this.chargeTooltip(), this.additiveTankTooltip().copy().withStyle(ChatFormatting.GRAY));
    }

    /** The name of the fluid's block ("Water", "Lava"); loader-neutral. */
    private static Component fluidName(Fluid fluid) {
        return fluid.defaultFluidState().createLegacyBlock().getBlock().getName();
    }

    /** Tooltip text for the charge gauge, e.g. "Water Bucket: 37/64 operations" or "No additive charge". */
    public Component chargeTooltip() {
        int max = this.menu.getChargeMax();
        ItemStack item = this.menu.getChargeItem();
        if (max <= 0 || item.isEmpty()) {
            return Component.translatable("container.renewable_minerals.geocycler.no_charge");
        }
        return Component.translatable("container.renewable_minerals.geocycler.charge", item.getHoverName(), this.menu.getChargeUses(), max);
    }

    // ---------------------------------------------------------------- labels & tooltips

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        super.extractLabels(graphics, xm, ym);
        GeocyclerStatus status = this.menu.getStatus();
        if (status.isStalled()) {
            // Full-width line between the machine area and the "Inventory" label
            graphics.text(this.font, Component.translatable(status.translationKey()), 8, STATUS_Y, COLOR_STALL, false);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        List<RecipeHolder<GeocyclingRecipe>> recipes = this.menu.getVisibleRecipes();
        for (int i = this.startIndex; i < this.startIndex + VISIBLE && i < recipes.size(); i++) {
            int bx = this.buttonX(i);
            int by = this.buttonY(i);
            if (mouseX >= bx && mouseY >= by && mouseX < bx + RECIPE_W && mouseY < by + RECIPE_H) {
                graphics.setComponentTooltipForNextFrame(this.font, recipeTooltip(recipes.get(i).value()), mouseX, mouseY);
                return;
            }
        }

        if (this.isHovering(ARROW_X, ARROW_Y, ARROW_W, ARROW_H, mouseX, mouseY)) {
            GeocyclerStatus status = this.menu.getStatus();
            graphics.setTooltipForNextFrame(this.font, Component.translatable(status.translationKey()), mouseX, mouseY);
            return;
        }

        if (this.isHovering(GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.setComponentTooltipForNextFrame(this.font, this.chargeGaugeTooltip(), mouseX, mouseY);
            return;
        }

        if (this.isHovering(FUEL_GAUGE_X, FUEL_GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(this.font, this.fuelTankTooltip(), mouseX, mouseY);
        }
    }

    private static List<Component> recipeTooltip(GeocyclingRecipe recipe) {
        List<Component> lines = new ArrayList<>();
        ItemStack result = recipe.resultStack();
        lines.add(result.getCount() > 1
                ? Component.empty().append(result.getHoverName()).append(" x" + result.getCount())
                : result.getHoverName());
        if (recipe.additive().isPresent()) {
            GeocyclingAdditive additive = recipe.additive().get();
            lines.add(Component.translatable("container.renewable_minerals.geocycler.additive",
                    additive.count(), additive.displayStack().getHoverName()).withStyle(ChatFormatting.BLUE));
            lines.add(Component.translatable("container.renewable_minerals.geocycler.additive_uses", additive.uses())
                    .withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("container.renewable_minerals.geocycler.no_additive").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        List<RecipeHolder<GeocyclingRecipe>> recipes = this.menu.getVisibleRecipes();
        for (int i = this.startIndex; i < this.startIndex + VISIBLE && i < recipes.size(); i++) {
            int bx = this.buttonX(i);
            int by = this.buttonY(i);
            if (event.x() >= bx && event.y() >= by && event.x() < bx + RECIPE_W && event.y() < by + RECIPE_H) {
                int global = this.menu.getRecipeIndex(recipes.get(i));
                if (this.menu.clickMenuButton(this.minecraft.player, global)) {
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.0F));
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, global);
                    return true;
                }
            }
        }
        int sx = this.leftPos + SCROLLER_X;
        int sy = this.topPos + SCROLLER_Y;
        if (event.x() >= sx && event.x() < sx + SCROLLER_W && event.y() >= sy && event.y() < sy + SCROLL_AREA_H) {
            this.scrolling = true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.scrolling && this.isScrollBarActive()) {
            int top = this.topPos + SCROLLER_Y;
            this.scrollOffs = Mth.clamp(((float) event.y() - top - SCROLLER_H / 2.0F) / (SCROLL_AREA_H - SCROLLER_H), 0.0F, 1.0F);
            this.startIndex = (int) (this.scrollOffs * this.getOffscreenRows() + 0.5) * RECIPES_COLUMNS;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.scrolling = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (super.mouseScrolled(x, y, scrollX, scrollY)) {
            return true;
        }
        if (this.isScrollBarActive()) {
            int rows = this.getOffscreenRows();
            this.scrollOffs = Mth.clamp(this.scrollOffs - (float) scrollY / rows, 0.0F, 1.0F);
            this.startIndex = (int) (this.scrollOffs * rows + 0.5) * RECIPES_COLUMNS;
        }
        return true;
    }

    private boolean isScrollBarActive() {
        return this.menu.getVisibleRecipes().size() > VISIBLE;
    }

    private int getOffscreenRows() {
        return (this.menu.getVisibleRecipes().size() + RECIPES_COLUMNS - 1) / RECIPES_COLUMNS - RECIPES_ROWS;
    }
}
