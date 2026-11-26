# Renewable Minerals

A small Minecraft **26.3** mod for **Fabric** and **NeoForge** (MultiLoader layout). It adds one block, the
**Geocycler**: a fuel-powered machine that turns common stones into other, otherwise non-renewable or hard-to-farm
minerals. It uses vanilla furnace fuels, and some recipes also need an additive.

## Crafting

```
I G I     I = iron ingot   G = grindstone
I S I     S = stonecutter  B = smooth stone
B B B
```

## Using the Geocycler

- Slots: **input**, **additive**, **fuel** and **output**.
- Any vanilla furnace fuel works. Burn time comes from the item's `minecraft:cooking_fuel` component. Fuel is only
  burnt when there is work to do. A lava bucket leaves an empty bucket behind.
- When an input item has more than one recipe, pick one with the recipe buttons, as on a stonecutter. The choice is
  saved in the block. An input with exactly one recipe runs on its own. The machine only runs the selected recipe. If
  something is missing (additive, fuel or output space), it stalls and shows the reason. It never
  falls back to another recipe.
- **Additive charges:** when a recipe needs an additive and no matching charge is stored, the machine takes `count`
  items from the additive slot. A recipe's remainder (an empty bucket for water) is left in the additive slot, just
  like a lava bucket leaves an empty bucket in a furnace's fuel slot. Take it out by hand or with a hopper below; until
  then it blocks the next additive. That charge then lasts `uses` operations, e.g. one water bucket processes a
  full stack of 64. The GUI shows the charge as `uses left/total`. The charge is saved in the block, but it is
  lost when the block is broken.
- The comparator output shows how full the input slot is.

### Automation (sides relative to the front)

| Side          | Access                                                                |
|---------------|-----------------------------------------------------------------------|
| Top           | insert → input                                                        |
| Back          | insert → fuel (fuels only)                                            |
| Left / Right  | insert → additive (only items that are an additive of some recipe)    |
| Bottom        | extract ← output, and empty buckets in the additive or fuel slot      |
| Front         | none                                                                  |

## Recipes (`renewable_minerals:geocycling`, 200 ticks, 1 input → 1 output)

| Input             | Additive (count consumed, operations per charge) | Result             |
|-------------------|--------------------------------------------------|--------------------|
| Cobblestone       | –                                                | Gravel             |
| Cobblestone       | –                                                | Andesite           |
| Cobblestone       | –                                                | Diorite            |
| Cobblestone       | –                                                | Granite            |
| Cobblestone       | –                                                | Cobbled Deepslate  |
| Gravel            | –                                                | Sand               |
| Gravel            | Water Bucket (1, 64) → Bucket                    | Dirt               |
| Sand              | Red Dye (1, 4)                                   | Red Sand           |
| Sand              | Water Bucket (1, 64) → Bucket                    | Clay               |
| Red Sand          | Water Bucket (1, 64) → Bucket                    | Clay               |
| Diorite           | Bone Meal (1, 1)                                 | Calcite            |
| Calcite           | Water Bucket (1, 64) → Bucket                    | Dripstone Block    |
| Cobbled Deepslate | –                                                | Tuff               |
| Basalt            | –                                                | Blackstone         |
| Basalt            | Gunpowder (1, 1)                                 | Sulfur             |
| Sulfur            | Redstone Dust (1, 1)                             | Cinnabar           |
| Blackstone        | –                                                | Netherrack         |
| Blackstone        | Gold Nugget (4, 1)                               | Gilded Blackstone  |
| Netherrack        | Water Bucket (1, 64) → Bucket                    | Soul Soil          |
| Soul Soil         | –                                                | Soul Sand          |

### Recipe format

```json
{
  "type": "renewable_minerals:geocycling",
  "input": "minecraft:gravel",
  "additive": {
    "ingredient": "minecraft:water_bucket",
    "count": 1,
    "uses": 64,
    "remainder": { "id": "minecraft:bucket" }
  },
  "result": { "id": "minecraft:dirt" },
  "processing_time": 200
}
```

`additive` is optional. Inside it, `ingredient` is a vanilla ingredient (an item id, a list or a `#tag`), `count` and
`uses` default to 1, and `remainder` is optional. The remainder replaces the consumed additive in the additive slot, so
if the slot would not be empty after taking `count` items (a stacked additive with a remainder), the machine stalls
instead of losing items. `processing_time` defaults to 200.

## Building

Run `./gradlew build`. It produces `fabric/build/libs/` and `neoforge/build/libs/`. The build needs Java 25. If no
Java 25 is installed, Gradle downloads one through the foojay toolchain resolver.

To run the game tests, use `./gradlew :fabric:runGametest` and `./gradlew :neoforge:runGameTestServer`. The tests
live in `common/src/gametest`. They are wired up in separate dev-only test mods, so they never ship in the jars.
`./gradlew :fabric:runClientGametest` starts a headless client (SDL offscreen driver, needs an EGL-capable driver
such as Mesa) that opens the Geocycler screen and selects a recipe with the mouse; screenshots go to
`fabric/runs/clientGametest/screenshots`.

Placeholder textures come from `tools/generate_textures.py`.

## Project layout

- `common/`: vanilla-only code (block, block entity, menu, recipe type and serializer, screen in `src/client`) and
  all assets and data.
- `fabric/`, `neoforge/`: thin loader modules (entrypoints, registration timing, recipe sync to the client, screen
  registration, metadata).
- A classic Forge module could be added later as `forge/`, using the same `multiloader-loader` convention plugin.

## License

All rights reserved. No license has been chosen yet.
