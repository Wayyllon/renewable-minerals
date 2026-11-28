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

### Fluid tanks (optional, for pipes)

The Geocycler has two internal tanks of **1 bucket (1000 mB)** each. Pipes are optional: everything also works with
buckets in the slots. Pipes from any mod that uses the standard fluid API (Fabric Transfer API, NeoForge fluid
capability), e.g. Pipster, can fill them. There is no hard or required dependency on any pipe mod.

- **Fuel tank** (back): takes any fluid whose bucket is a furnace fuel, i.e. lava. When the machine needs heat and
  has work, it burns the tank first, 1/10 bucket (100 mB) at a time. Each step gives 1/10 of the bucket's burn time
  (lava: 2000 ticks, 10 operations). Only when the tank holds less than 100 mB is the fuel slot used.
- **Additive tank** (left/right): takes any fluid whose bucket is the additive of at least one recipe that consumes
  it one at a time (`count` 1), i.e. water. When a recipe needs that additive and no usable charge is stored, a
  **full bucket** (1000 mB) in the tank is used before the additive slot. It gives the same charge as the bucket item
  (water: 64 operations), with no empty bucket left over. Less than a full bucket is never used, and a stored charge
  is always used up before the tank is touched.
- One fluid per tank. Fluids can only be piped in, never out. Tank contents are saved with the block but lost when it
  is broken, like the charge, and never copied onto the item.
- The GUI shows the fuel tank as a thin orange gauge next to the fuel slot (tooltip `Fuel tank: Lava 400 / 1000 mB`).
  The additive tank is a line in the charge gauge's tooltip (`Tank: Water 250 / 1000 mB`).
- Units: 1 bucket = 1000 mB (NeoForge) = 81000 droplets (Fabric). Internally the tanks count droplets, so both
  loaders convert without rounding.

### Automation (sides relative to the front)

| Side          | Items                                                                 | Fluids (insert only)    |
|---------------|-----------------------------------------------------------------------|-------------------------|
| Top           | insert → input                                                        | none                    |
| Back          | insert → fuel (fuels only)                                            | → fuel tank (lava)      |
| Left / Right  | insert → additive (only items that are an additive of some recipe)    | → additive tank (water) |
| Bottom        | extract ← output, and empty buckets in the additive or fuel slot      | none                    |
| Front         | none                                                                  | none                    |

## Recipes (`renewable_minerals:geocycling`, 200 ticks, 1 input → 1 output, except where the result lists a count)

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
| Sand              | Water Bucket (1, 64) → Bucket                    | 4 Clay Balls       |
| Red Sand          | Water Bucket (1, 64) → Bucket                    | 4 Clay Balls       |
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
instead of losing items. `result` may carry a `count` (default 1, e.g. `"count": 4` for clay balls); the machine only starts an operation when
the output slot has room for the whole count. `processing_time` defaults to 200.

## Building

Run `./gradlew build`. It produces `fabric/build/libs/` and `neoforge/build/libs/`. The build needs Java 25. If no
Java 25 is installed, Gradle downloads one through the foojay toolchain resolver.

To run the game tests, use `./gradlew :fabric:runGametest` and `./gradlew :neoforge:runGameTestServer`. The tests
live in `common/src/gametest`. They are wired up in separate dev-only test mods, so they never ship in the jars.
The pipe integration test uses [Pipster](https://modrinth.com/mod/pipster) from Modrinth's maven as a test-only
dependency of the game-test source sets. It is neither bundled nor required.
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
