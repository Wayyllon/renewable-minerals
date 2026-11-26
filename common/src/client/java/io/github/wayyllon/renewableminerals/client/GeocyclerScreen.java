package io.github.wayyllon.renewableminerals.client;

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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Geocycler GUI. The background is drawn with plain fills; progress/flame/recipe-button sprites are referenced from
 * the vanilla GUI atlas (not copied).
 */
public class GeocyclerScreen extends AbstractContainerScreen<GeocyclerMenu> {
    private static final Identifier LIT_PROGRESS_SPRITE = Identifier.withDefaultNamespace("container/furnace/lit_progress");
    private static final Identifier BURN_PROGRESS_SPRITE = Identifier.withDefaultNamespace("container/furnace/burn_progress");
    private static final Identifier SCROLLER_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/scroller");
    private static final Identifier SCROLLER_DISABLED_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/scroller_disabled");
    private static final Identifier RECIPE_SELECTED_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/recipe_selected");
    private static final Identifier RECIPE_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/recipe_highlighted");
    private static final Identifier RECIPE_SPRITE = Identifier.withDefaultNamespace("container/stonecutter/recipe");

    private static final int IMAGE_WIDTH = 176;
    private static final int IMAGE_HEIGHT = 186;
    private static final int RECIPES_X = 58;
    private static final int RECIPES_Y = 14;
    private static final int RECIPES_COLUMNS = 4;
    private static final int RECIPES_ROWS = 2;
    private static final int RECIPE_W = 16;
    private static final int RECIPE_H = 18;
    private static final int VISIBLE = RECIPES_COLUMNS * RECIPES_ROWS;
    private static final int SCROLLER_X = 126;
    private static final int SCROLLER_Y = 14;
    private static final int SCROLLER_W = 12;
    private static final int SCROLLER_H = 15;
    private static final int SCROLL_AREA_H = RECIPES_ROWS * RECIPE_H;
    private static final int ARROW_X = 66;
    private static final int ARROW_Y = 53;
    private static final int FLAME_X = 13;
    private static final int FLAME_Y = 36;

    private static final int COLOR_PANEL = 0xFFC6C6C6;
    private static final int COLOR_LIGHT = 0xFFFFFFFF;
    private static final int COLOR_DARK = 0xFF555555;
    private static final int COLOR_SLOT_DARK = 0xFF373737;
    private static final int COLOR_SLOT = 0xFF8B8B8B;
    private static final int COLOR_LABEL = 0xFF404040;
    private static final int COLOR_STALL = 0xFFAA2222;

    private float scrollOffs;
    private boolean scrolling;
    private int startIndex;
    private ItemStack lastInput = ItemStack.EMPTY;

    public GeocyclerScreen(GeocyclerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT);
        this.inventoryLabelY = IMAGE_HEIGHT - 94;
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

        // Recipe list frame
        drawInset(graphics, x + RECIPES_X - 1, y + RECIPES_Y - 1, RECIPES_COLUMNS * RECIPE_W + 2, SCROLL_AREA_H + 2);

        // Flame (empty background tinted, then the lit part)
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, LIT_PROGRESS_SPRITE, x + FLAME_X, y + FLAME_Y, 14, 14, 0xFF6B6B6B);
        if (this.menu.isLit()) {
            int h = Mth.ceil(this.menu.getLitProgress() * 13.0F) + 1;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, LIT_PROGRESS_SPRITE, 14, 14, 0, 14 - h, x + FLAME_X, y + FLAME_Y + 14 - h, 14, h);
        }

        // Progress arrow
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BURN_PROGRESS_SPRITE, x + ARROW_X, y + ARROW_Y, 24, 16, 0xFF6B6B6B);
        int w = Mth.ceil(this.menu.getProgress() * 24.0F);
        if (w > 0) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BURN_PROGRESS_SPRITE, 24, 16, 0, 0, x + ARROW_X, y + ARROW_Y, w, 16);
        }

        // Scroller
        int scrollY = (int) ((SCROLL_AREA_H - SCROLLER_H) * this.scrollOffs);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, this.isScrollBarActive() ? SCROLLER_SPRITE : SCROLLER_DISABLED_SPRITE,
                x + SCROLLER_X, y + SCROLLER_Y + scrollY, SCROLLER_W, SCROLLER_H);

        this.extractRecipeButtons(graphics, mouseX, mouseY);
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
            int bx = this.leftPos + RECIPES_X + (i - this.startIndex) % RECIPES_COLUMNS * RECIPE_W;
            int by = this.topPos + RECIPES_Y + (i - this.startIndex) / RECIPES_COLUMNS * RECIPE_H;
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
            if (holder.value().additive().isPresent()) {
                // small marker in the corner: this recipe needs an additive
                graphics.fill(bx + 12, by + 2, bx + 15, by + 5, 0xFF3F76E4);
            }
        }
    }

    // ---------------------------------------------------------------- labels & tooltips

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        super.extractLabels(graphics, xm, ym);
        int max = this.menu.getChargeMax();
        String charge = max > 0 ? this.menu.getChargeUses() + "/" + max : "-";
        int cx = GeocyclerMenu.ADDITIVE_X + 8 - this.font.width(charge) / 2;
        graphics.text(this.font, charge, cx, GeocyclerMenu.ADDITIVE_Y + 19, COLOR_LABEL, false);

        GeocyclerStatus status = this.menu.getStatus();
        if (status.isStalled()) {
            Component text = Component.translatable(status.translationKey());
            graphics.text(this.font, text, 8, 80, COLOR_STALL, false);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        List<RecipeHolder<GeocyclingRecipe>> recipes = this.menu.getVisibleRecipes();
        for (int i = this.startIndex; i < this.startIndex + VISIBLE && i < recipes.size(); i++) {
            int bx = this.leftPos + RECIPES_X + (i - this.startIndex) % RECIPES_COLUMNS * RECIPE_W;
            int by = this.topPos + RECIPES_Y + (i - this.startIndex) / RECIPES_COLUMNS * RECIPE_H;
            if (mouseX >= bx && mouseY >= by && mouseX < bx + RECIPE_W && mouseY < by + RECIPE_H) {
                graphics.setComponentTooltipForNextFrame(this.font, recipeTooltip(recipes.get(i).value()), mouseX, mouseY);
                return;
            }
        }

        int ax = this.leftPos + ARROW_X;
        int ay = this.topPos + ARROW_Y;
        if (mouseX >= ax && mouseY >= ay && mouseX < ax + 24 && mouseY < ay + 16) {
            GeocyclerStatus status = this.menu.getStatus();
            graphics.setTooltipForNextFrame(this.font, Component.translatable(status.translationKey()), mouseX, mouseY);
            return;
        }

        int cx = this.leftPos + GeocyclerMenu.ADDITIVE_X;
        int cy = this.topPos + GeocyclerMenu.ADDITIVE_Y + 18;
        if (mouseX >= cx - 2 && mouseY >= cy && mouseX < cx + 20 && mouseY < cy + 10) {
            Component tip = this.menu.getChargeMax() > 0
                    ? Component.translatable("container.renewable_minerals.geocycler.charge", this.menu.getChargeUses(), this.menu.getChargeMax())
                    : Component.translatable("container.renewable_minerals.geocycler.no_charge");
            graphics.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    private static List<Component> recipeTooltip(GeocyclingRecipe recipe) {
        List<Component> lines = new ArrayList<>();
        lines.add(recipe.resultStack().getHoverName());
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
            int bx = this.leftPos + RECIPES_X + (i - this.startIndex) % RECIPES_COLUMNS * RECIPE_W;
            int by = this.topPos + RECIPES_Y + (i - this.startIndex) / RECIPES_COLUMNS * RECIPE_H;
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
