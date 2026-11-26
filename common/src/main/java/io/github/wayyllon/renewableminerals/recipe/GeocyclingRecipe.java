package io.github.wayyllon.renewableminerals.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * {@code renewable_minerals:geocycling}: one input item becomes one result item, optionally using an additive charge.
 */
public record GeocyclingRecipe(Ingredient input, Optional<GeocyclingAdditive> additive, ItemStackTemplate result, int processingTime)
        implements Recipe<SingleRecipeInput> {
    public static final int DEFAULT_PROCESSING_TIME = 200;

    public static final MapCodec<GeocyclingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC.fieldOf("input").forGetter(GeocyclingRecipe::input),
            GeocyclingAdditive.CODEC.optionalFieldOf("additive").forGetter(GeocyclingRecipe::additive),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(GeocyclingRecipe::result),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("processing_time", DEFAULT_PROCESSING_TIME).forGetter(GeocyclingRecipe::processingTime)
    ).apply(i, GeocyclingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GeocyclingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, GeocyclingRecipe::input,
            ByteBufCodecs.optional(GeocyclingAdditive.STREAM_CODEC), GeocyclingRecipe::additive,
            ItemStackTemplate.STREAM_CODEC, GeocyclingRecipe::result,
            ByteBufCodecs.VAR_INT, GeocyclingRecipe::processingTime,
            GeocyclingRecipe::new
    );

    public static final RecipeSerializer<GeocyclingRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    @Override
    public boolean matches(SingleRecipeInput recipeInput, Level level) {
        return this.input.test(recipeInput.item());
    }

    public boolean matchesInput(ItemStack stack) {
        return !stack.isEmpty() && this.input.test(stack);
    }

    @Override
    public ItemStack assemble(SingleRecipeInput recipeInput) {
        return this.result.create();
    }

    public ItemStack resultStack() {
        return this.result.create();
    }

    @Override
    public boolean isSpecial() {
        // Not shown in the vanilla recipe book; the Geocycler has its own selector.
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public RecipeSerializer<GeocyclingRecipe> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public RecipeType<GeocyclingRecipe> getType() {
        return RMContent.GEOCYCLING;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RMContent.GEOCYCLING_BOOK_CATEGORY;
    }
}
