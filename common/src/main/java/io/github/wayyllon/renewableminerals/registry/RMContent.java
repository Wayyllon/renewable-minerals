package io.github.wayyllon.renewableminerals.registry;

import io.github.wayyllon.renewableminerals.Constants;
import io.github.wayyllon.renewableminerals.block.GeocyclerBlock;
import io.github.wayyllon.renewableminerals.block.GeocyclerBlockEntity;
import io.github.wayyllon.renewableminerals.menu.GeocyclerMenu;
import io.github.wayyllon.renewableminerals.platform.Services;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipe;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;

/**
 * All registered content. Each loader calls the {@code register*} methods at the point its registration model allows
 * (Fabric: during mod init; NeoForge: inside the RegisterEvent for the matching registry).
 */
public final class RMContent {
    public static final Identifier GEOCYCLER_ID = id("geocycler");
    public static final Identifier GEOCYCLING_ID = id("geocycling");

    public static Block GEOCYCLER;
    public static Item GEOCYCLER_ITEM;
    public static BlockEntityType<GeocyclerBlockEntity> GEOCYCLER_BLOCK_ENTITY;
    public static MenuType<GeocyclerMenu> GEOCYCLER_MENU;
    public static RecipeType<GeocyclingRecipe> GEOCYCLING;
    public static RecipeBookCategory GEOCYCLING_BOOK_CATEGORY;

    private RMContent() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Constants.MOD_ID, path);
    }

    public static void registerBlocks() {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, GEOCYCLER_ID);
        GEOCYCLER = Registry.register(BuiltInRegistries.BLOCK, key, new GeocyclerBlock(BlockBehaviour.Properties.of()
                .setId(key)
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(3.5F)
                .sound(SoundType.STONE)
                .lightLevel(state -> state.getValue(GeocyclerBlock.LIT) ? 13 : 0)));
    }

    public static void registerItems() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, GEOCYCLER_ID);
        GEOCYCLER_ITEM = Registry.register(BuiltInRegistries.ITEM, key,
                new BlockItem(GEOCYCLER, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
    }

    public static void registerBlockEntities() {
        GEOCYCLER_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, GEOCYCLER_ID,
                new BlockEntityType<>(GeocyclerBlockEntity::new, Set.of(GEOCYCLER)));
    }

    public static void registerMenus() {
        GEOCYCLER_MENU = Registry.register(BuiltInRegistries.MENU, GEOCYCLER_ID,
                Services.PLATFORM.createMenuType(GeocyclerMenu::new));
    }

    public static void registerRecipeTypes() {
        GEOCYCLING = Registry.register(BuiltInRegistries.RECIPE_TYPE, GEOCYCLING_ID, new RecipeType<GeocyclingRecipe>() {
            @Override
            public String toString() {
                return GEOCYCLING_ID.toString();
            }
        });
    }

    public static void registerRecipeSerializers() {
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, GEOCYCLING_ID, GeocyclingRecipe.SERIALIZER);
    }

    public static void registerRecipeBookCategories() {
        GEOCYCLING_BOOK_CATEGORY = Registry.register(BuiltInRegistries.RECIPE_BOOK_CATEGORY, GEOCYCLING_ID, new RecipeBookCategory());
    }

    /** Registers everything in dependency order (used by loaders that allow it, e.g. Fabric). */
    public static void registerAll() {
        registerBlocks();
        registerItems();
        registerBlockEntities();
        registerMenus();
        registerRecipeTypes();
        registerRecipeSerializers();
        registerRecipeBookCategories();
    }
}
