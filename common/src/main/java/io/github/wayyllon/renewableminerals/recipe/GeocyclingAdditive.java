package io.github.wayyllon.renewableminerals.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * One accepted additive of a geocycling recipe. A recipe may list several (e.g. a water bucket or a water bottle); the
 * first one that matches the item is used.
 *
 * @param ingredient the vanilla ingredient the additive item must match (item id, list or {@code #tag})
 * @param components data components the item must carry as well (exact match), e.g. a potion's contents; optional
 * @param count      items consumed from the additive slot each time a new charge is loaded
 * @param uses       operations a single charge lasts
 * @param remainder  item that replaces the consumed additive in the additive slot (e.g. an empty bucket). If the slot
 *                   would not be empty after consuming {@code count} items, the machine stalls instead.
 */
public record GeocyclingAdditive(Ingredient ingredient, Optional<DataComponentExactPredicate> components, int count, int uses,
                                 Optional<ItemStackTemplate> remainder) {
    public static final Codec<GeocyclingAdditive> CODEC = RecordCodecBuilder.create(i -> i.group(
            Ingredient.CODEC.fieldOf("ingredient").forGetter(GeocyclingAdditive::ingredient),
            DataComponentExactPredicate.CODEC.optionalFieldOf("components").forGetter(GeocyclingAdditive::components),
            ExtraCodecs.intRange(1, 64).optionalFieldOf("count", 1).forGetter(GeocyclingAdditive::count),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("uses", 1).forGetter(GeocyclingAdditive::uses),
            ItemStackTemplate.CODEC.optionalFieldOf("remainder").forGetter(GeocyclingAdditive::remainder)
    ).apply(i, GeocyclingAdditive::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GeocyclingAdditive> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, GeocyclingAdditive::ingredient,
            ByteBufCodecs.optional(DataComponentExactPredicate.STREAM_CODEC), GeocyclingAdditive::components,
            ByteBufCodecs.VAR_INT, GeocyclingAdditive::count,
            ByteBufCodecs.VAR_INT, GeocyclingAdditive::uses,
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC), GeocyclingAdditive::remainder,
            GeocyclingAdditive::new
    );

    public boolean test(ItemStack stack) {
        return !stack.isEmpty() && this.ingredient.test(stack) && this.components.map(p -> p.test(stack)).orElse(true);
    }

    /** A representative stack (with the required components) for display purposes. */
    @SuppressWarnings("deprecation") // Ingredient#items is fine for display; vanilla screens use it the same way
    public ItemStack displayStack() {
        Optional<Holder<Item>> item = this.ingredient.items().findFirst();
        return item.map(holder -> {
            ItemStack stack = new ItemStack(holder, this.count);
            this.components.ifPresent(p -> stack.applyComponents(p.asPatch()));
            return stack;
        }).orElse(ItemStack.EMPTY);
    }
}
