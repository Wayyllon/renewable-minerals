package io.github.wayyllon.renewableminerals.recipe;

import io.github.wayyllon.renewableminerals.registry.RMContent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Lookup of geocycling recipes on either side. The server reads its recipe manager; the client uses the copy that
 * the loader-specific glue receives through recipe synchronisation. Both sides sort by recipe id so that indices
 * (used for menu buttons and data slots) agree.
 */
public final class GeocyclingRecipes {
    private static final Comparator<RecipeHolder<GeocyclingRecipe>> BY_ID =
            Comparator.comparing(holder -> holder.id().identifier().toString());

    private static volatile List<RecipeHolder<GeocyclingRecipe>> clientRecipes = List.of();
    private static @Nullable RecipeManager cachedManager;
    private static List<RecipeHolder<GeocyclingRecipe>> cachedServerRecipes = List.of();

    private GeocyclingRecipes() {
    }

    /** Called by loader client glue when recipes arrive from the server. */
    public static void setClientRecipes(Collection<RecipeHolder<GeocyclingRecipe>> recipes) {
        List<RecipeHolder<GeocyclingRecipe>> sorted = new ArrayList<>(recipes);
        sorted.sort(BY_ID);
        clientRecipes = List.copyOf(sorted);
    }

    @SuppressWarnings("unchecked")
    public static synchronized List<RecipeHolder<GeocyclingRecipe>> all(@Nullable Level level) {
        if (level instanceof ServerLevel serverLevel) {
            RecipeManager manager = serverLevel.recipeAccess();
            if (manager != cachedManager) {
                List<RecipeHolder<GeocyclingRecipe>> list = new ArrayList<>();
                for (RecipeHolder<?> holder : manager.getRecipes()) {
                    if (holder.value().getType() == RMContent.GEOCYCLING) {
                        list.add((RecipeHolder<GeocyclingRecipe>) holder);
                    }
                }
                list.sort(BY_ID);
                cachedServerRecipes = List.copyOf(list);
                cachedManager = manager;
            }
            return cachedServerRecipes;
        }
        return clientRecipes;
    }

    /** Every recipe whose input accepts the stack, in id order. */
    public static List<RecipeHolder<GeocyclingRecipe>> validFor(@Nullable Level level, ItemStack input) {
        if (input.isEmpty()) {
            return List.of();
        }
        List<RecipeHolder<GeocyclingRecipe>> result = new ArrayList<>();
        for (RecipeHolder<GeocyclingRecipe> holder : all(level)) {
            if (holder.value().matchesInput(input)) {
                result.add(holder);
            }
        }
        return result;
    }

    public static int indexOf(@Nullable Level level, @Nullable RecipeHolder<GeocyclingRecipe> holder) {
        return holder == null ? -1 : all(level).indexOf(holder);
    }

    public static @Nullable RecipeHolder<GeocyclingRecipe> byIndex(@Nullable Level level, int index) {
        List<RecipeHolder<GeocyclingRecipe>> list = all(level);
        return index >= 0 && index < list.size() ? list.get(index) : null;
    }

    /** True if the stack is the additive of at least one geocycling recipe. */
    public static boolean isAdditive(@Nullable Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (RecipeHolder<GeocyclingRecipe> holder : all(level)) {
            if (holder.value().additiveFor(stack).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /**
     * True if the stack is the additive of at least one geocycling recipe that consumes it one at a time
     * ({@code count == 1}). Only such additives can be charged from a bucket of fluid in the additive tank, so only
     * their fluids are accepted there (anything else would sit in the tank unusable).
     */
    public static boolean isSingleAdditive(@Nullable Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (RecipeHolder<GeocyclingRecipe> holder : all(level)) {
            for (GeocyclingAdditive a : holder.value().additives()) {
                if (a.count() == 1 && a.test(stack)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** True if the stack is an input of at least one geocycling recipe. */
    public static boolean isInput(@Nullable Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (RecipeHolder<GeocyclingRecipe> holder : all(level)) {
            if (holder.value().matchesInput(stack)) {
                return true;
            }
        }
        return false;
    }
}
