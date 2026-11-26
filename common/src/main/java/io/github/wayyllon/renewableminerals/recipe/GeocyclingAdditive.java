package io.github.wayyllon.renewableminerals.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.PotionIngredient;

/**
 * The additive part of a geocycling recipe.
 *
 * <p>{@code ingredient} uses vanilla's {@link PotionIngredient} format (the one brewing recipes use):
 * {@code {"item": <ingredient>, "potion_contents": {"potions": "minecraft:water"}}} where {@code potion_contents}
 * is optional. That lets a water bottle be matched by its potion contents component.
 *
 * @param ingredient the predicate the additive item must pass
 * @param count      items consumed from the additive slot each time a new charge is loaded
 * @param uses       operations a single charge lasts
 * @param remainder  item returned to the byproduct slot when a charge is loaded (e.g. a glass bottle)
 */
public record GeocyclingAdditive(PotionIngredient ingredient, int count, int uses, Optional<ItemStackTemplate> remainder) {
    public static final Codec<GeocyclingAdditive> CODEC = RecordCodecBuilder.create(i -> i.group(
            PotionIngredient.MAP_CODEC.codec().fieldOf("ingredient").forGetter(GeocyclingAdditive::ingredient),
            ExtraCodecs.intRange(1, 64).optionalFieldOf("count", 1).forGetter(GeocyclingAdditive::count),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("uses", 1).forGetter(GeocyclingAdditive::uses),
            ItemStackTemplate.CODEC.optionalFieldOf("remainder").forGetter(GeocyclingAdditive::remainder)
    ).apply(i, GeocyclingAdditive::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GeocyclingAdditive> STREAM_CODEC = StreamCodec.composite(
            PotionIngredient.STREAM_CODEC, GeocyclingAdditive::ingredient,
            ByteBufCodecs.VAR_INT, GeocyclingAdditive::count,
            ByteBufCodecs.VAR_INT, GeocyclingAdditive::uses,
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC), GeocyclingAdditive::remainder,
            GeocyclingAdditive::new
    );

    public boolean test(ItemStack stack) {
        return !stack.isEmpty() && this.ingredient.test(stack);
    }

    /** A representative stack for display purposes (e.g. a water bottle rather than an uncoloured potion). */
    public ItemStack displayStack() {
        Optional<Holder<Item>> item = this.ingredient.ingredient().items().findFirst();
        if (item.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Optional<Holder<Potion>> potion = this.ingredient.potions()
                .flatMap(p -> p.potions())
                .flatMap(set -> set.stream().findFirst());
        if (potion.isPresent()) {
            return PotionContents.createItemStack(item.get().value(), potion.get());
        }
        return new ItemStack(item.get(), this.count);
    }
}
