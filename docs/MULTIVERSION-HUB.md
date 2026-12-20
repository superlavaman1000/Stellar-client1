# The Combat Hub on every Minecraft version

Stellar Orbit (Practice, the Combat Hub) used to ship as a 26.3 world in a ZIP (`orbit-hub.zip`). A world save
only opens in its own version or newer, so that doesn't work for 1.21 to 1.21.11. The hub now ships as
**version-independent data** (`src/main/resources/assets/stellar/practice/orbit-hub.hub`, about 0.95 MB) and
Stellar **builds the world on the player's PC** the first time they press Practice. Every version uses this path,
26.3 included. On 26.3 the built world matches the old ZIP exactly: all 4056 chunks (blocks, biomes, chests,
signs) and all 52 kit and supply stations, slot by slot.

Code: `src/main/java/com/stellarclient/practice/hub/` (format, builder, version table) plus
`practice/dojo/OrbitHubFilter.java` (what a missing item means for a kit station) and the mixin
`mixin/dojo/HubTerrainHook.java`.

## The format (`HubData`)

One gzip stream:

```
UTF "STELLAR-HUB", int format (1)
int n, n bytes   header: UTF-8 JSON
int chunks       per chunk: int x, int z, long hash, int n, n bytes body
int n, n bytes   block entities: UTF-8 JSON array
```

- **Header**: `blocks` (the block-state palette as strings, `minecraft:chest[facing=south,type=right,waterlogged=false]`),
  `biomes` (ids), `world` (spawn, yaw, time of day, difficulty, game type, the flat generator layers and biome,
  every game rule that isn't the default, by its 26.x id), `files` (the world's marker files, base64:
  `combat_hub.txt`, `orbit_hub.txt`, `deepslate.txt`, `training.cfg`, `icon.png`), plus name, layout, the
  Minecraft version it was exported from and the date.
- **Chunk body**: varint section count; per section a signed byte y, a local palette (varint count, varint
  indexes into `blocks`), run-length pairs (varint run, varint local index) over the 4096 blocks in Minecraft's
  y-z-x order when the palette has more than one entry, then the same for the 64 biome cells. No light, no
  heightmaps, no Minecraft chunk format: the game computes those itself.
- **Block entities**: one JSON object per block entity: `pos`, `id`, and
  - signs: `waxed`, `front`/`back` with `color`, `glow` and `lines` (text components as JSON),
  - containers: `items` as `[{slot, item}]`, where `item` is `ItemStack.CODEC` JSON (`id`, `count`,
    `components`), and the rest of the block entity's NBT,
  - anything else: its NBT as SNBT (`nbt`).
- **hash**: FNV-64 of the body plus that chunk's block entities (canonical JSON). `HubExport.verify` re-encodes a
  live world and compares hashes, so a built world can be proven identical to its data.

`HubData` is plain Java and Gson, so it reads the same in every version.

## How the builder works (`HubBuilder`)

1. Practice finds no hub (or an unfinished build, `hub_build.json` in the folder) and calls `PracticeWorld.build`.
   An existing hub with an older layout is moved aside as a dated backup first, never deleted.
2. A fresh flat world is created (spectator, commands on, no structures) with `hub_build.json` in it.
3. `HubTerrainHook` cancels vanilla terrain generation (`ChunkStatusTasks.buildTerrain`) for every chunk the data
   has and `HubTerrain.fill` writes the blocks and biomes instead. Vanilla then lights the chunk and promotes it to
   full as usual. Chunks outside the hub stay plain flat ground (bedrock and sandstone, like the original).
4. Each server tick (`ServerHook` calls `HubBuilder.serverTick`) keeps a window of 96 chunks force-loaded. As each
   loads, its chests, signs and other block entities are filled from the JSON (items through the version filter).
5. Then game rules, time, weather, difficulty and spawn are set with commands, `HubBuilder.post`
   (`OrbitHubFilter.apply`) handles kits that lost items, `hub_version.txt` is written and the world saves.
6. The client shows a progress screen meanwhile ("Building Stellar Orbit for Minecraft X", percent). When done it
   leaves the world, turns it into the hub (level.dat: adventure mode, no player, world name; player data
   removed; marker files written; `stellar_practice.txt` with `layout 2`; `hub_build.json` removed) and opens it.

On 26.3 a full build takes about 18 seconds. An interrupted build restarts from scratch next time (the folder keeps
`hub_build.json` and `stellar_practice.txt`, so it stays Stellar's own).

## Versions: the one table (`HubVersions`)

Things the hub data may hold that are newer than 1.21. The builder leaves out anything newer than the running
version. It also asks the running game's registries, so something missing from this table is still caught. A
test can pretend to be an older version (`HubVersions.pretend` or `-Dstellar.hub.pretend=1.21.10`); that uses
this table only, so keep it complete for everything the data holds.

| Since | Items, blocks, enchantments |
|---|---|
| 1.21.2 | bundles (`*_bundle`) |
| 1.21.4 | resin (clump, block, bricks and their stairs/slabs/walls), pale oak everything, creaking heart, eyeblossoms |
| 1.21.5 | blue and brown eggs, leaf litter, wildflowers, bush, firefly bush, dry grass, cactus flower, test blocks |
| 1.21.6 | dried ghast, harnesses, happy ghast spawn egg, Tears disc |
| 1.21.7 | Lava Chicken disc |
| 1.21.9 | copper tools and armor, copper nugget, copper golem, copper chests, bars, chains, lanterns, torch, shelves, lightning rod variants, `iron_chain` (the renamed chain) |
| 1.21.11 | spears (`*_spear`), the Lunge enchantment, nautilus armor and new spawn eggs |

What the current hub actually uses from this table: spears and Lunge (kit 26 Spear Mace, kit 32 TNT PvP,
supply 18 Spears, a Lunge book), copper swords, axes and armor (supplies 16 and 24), blue and brown eggs, resin
bricks, and `iron_chain` blocks.

**Blocks** a version lacks are swapped (same properties where they fit): `iron_chain` and copper chains to
`chain`, copper bars to `iron_bars`, copper lanterns to `lantern`, copper torch to `torch`, copper chests to
`chest`, shelves to `bookshelf`, pale oak to dark oak, resin bricks to bricks, plants to air or short grass.
Anything else becomes stone. Every swap and removal is listed in `hub_version.txt` ("left out ...").

**Game rules** were renamed to snake_case ids in 1.21.11; below that the builder uses the old camelCase names
(`spawn_mobs` to `doMobSpawning`; `!` means the old rule is the inverse, like `player_movement_check` to
`!disablePlayerMovementCheck`). A rule the version doesn't have is skipped.

### Kits that lose items (`OrbitHubFilter`)

- A kit whose **hotbar** lost the thing it is named after is not left half-empty. Below 1.21.11 that is kit 26
  **Spear Mace**: both its chests are emptied and its sign's third line says **"Needs 1.21.11+"**. `/kit 26` and
  its button say "Spear Mace needs Minecraft 1.21.11 or newer. Gear unchanged." and the kit list shows it as
  "Needs Minecraft 1.21.11+".
- A kit that only lost an extra keeps everything else: kit 32 **TNT PvP** is complete except its spear slot.
- A supply chest left with nothing in it gets "Needs X+" on its sign's fourth line: supply 18 **Spears**.
  Supplies that only lost some items (copper on 1.21 to 1.21.8, eggs below 1.21.5) keep the rest.
- `hub_version.txt` lists these as `kit 26 Spear Mace needs 1.21.11` and `supply 18 Spears needs 1.21.11`;
  `OrbitHub` reads them, and the player gets one chat line about it on arrival.

## Changing the hub

The data is exported from a hub world, so edit the world and export it again:

1. Open the hub (Practice), use builder mode to change it, leave the world. Don't wander far outside the hub:
   every saved chunk is exported, and new chunks make the file bigger.
2. Export, with the world folder (or a ZIP of it) as the source:
   ```
   STELLAR_GAMETEST_ONLY=orbitexport STELLAR_HUB_SOURCE="C:\path\to\saves\Stellar Orbit Hub" ./gradlew runClientGameTest
   ```
   It opens the source, writes `build/run/orbit/orbit-hub.hub`, then builds a hub from that file and compares:
   `[HUBEXPORT] chunks identical N/N` and `[HUBEXPORT] chests identical 52/52` must be full. `before.txt` and
   `after.txt` next to it are every kit and supply chest, slot by slot. Screenshots `orbitexport-source-*` and
   `orbitexport-built-*` show the same places in both.
3. Copy `build/run/orbit/orbit-hub.hub` to `src/main/resources/assets/stellar/practice/`. If the layout changed
   in a way old copies must not keep, raise `PracticeWorld.LAYOUT` (older copies are then backed up and rebuilt).
4. Run `STELLAR_GAMETEST_ONLY=orbit` (and `orbitcompat` with the add-on jars). The "hub data" section checks the
   built hub against the bundled data; "older version" builds one as 1.21.10.

Without `STELLAR_HUB_SOURCE`, `orbitexport` rebuilds the bundled data and exports it again (a round trip check).
The old `orbitbuild` tool still makes a hub world from the 26.3 code stations; export its result the same way.

Export on the newest version only. Data exported on 26.3 builds on every version; never hand-edit block-state
strings for an older version, the table and fallbacks do that.

## Fight maps (`OrbitMaps`)

City, Desert Oasis and Dojo are not in the hub data. Each is drawn in code (`CityMap`, `OasisMap`, `DojoMap` on a
`MapCanvas`) and placed into the hub world the first time someone travels there (`/arena city|oasis|dojo`, the
signs over the arena gates on the PLAY wall, the Practice screen, `/orbit`). Placing takes a few seconds (a few
chunks a tick, with a progress line); `stellar_maps.txt` in the world folder records each map and its version.

- They are arenas 5 to 7 (areas 4, 5, 6) at `HubRoom.cx(area)` = x 6912, 8448, 9984, z 768: the bot, the blue and
  red pads (z +10 and -10), the dock buttons, `/resetarena` and the block journal work as in the biome arenas.
  Breakable inside; the outer ring (|x| or |z| past `OrbitMaps.INNER`) and everything at y 56 and below is fixed.
- A map is only placed where the world is still the empty flat ground (nothing above y 8); otherwise the player
  is told and nothing is built. A map that is already ours (any version) is rebuilt in place.
- Blocks are named as in commands and resolved like the hub data (`HubTerrain.state`), so the builders use only
  blocks every version has (nothing newer than 1.21). Water goes in last, then fences, panes, walls and stairs
  are connected.
- Changing a map's design: raise its number in `OrbitMaps.VERSIONS` so worlds that have it rebuild it.
- Pictures and checks: `STELLAR_GAMETEST_ONLY=orbitmaps` (`STELLAR_MAPS=city,oasis,dojo`, `STELLAR_MAPS_REBUILD=1`).

## For agents porting Stellar to an older version

Version-independent and expected to compile unchanged: `HubData`, `HubVersions`, `OrbitHubFilter` (except
the sign calls below). Everything else in `practice/hub` touches Minecraft and is written against 26.3. Check:

- **Terrain hook**: `ChunkStatusTasks.buildTerrain(WorldGenContext, ChunkStep, StaticCache2D<GenerationChunkHolder>, ChunkAccess)`
  is `generateNoise` in 1.21.x (same parameters since 1.21; check the step type). The mixin must still target it.
- `ChunkAccess.fillBiomesFromNoise(BiomeResolver)` takes a `Climate.Sampler` too in 1.21.x
  (`fillBiomesFromNoise(resolver, sampler)`; pass the generator's sampler or any, the resolver ignores it).
- `Heightmap.primeHeightmaps`, `LevelChunkSection.setBlockState(x, y, z, state, false)`: unchanged.
- `Identifier` is `ResourceLocation` before 1.21.11 (`Identifier.tryParse` to `ResourceLocation.tryParse`,
  `ResourceKey.identifier()` to `location()`).
- `ChunkPos` is a record with `x()`/`z()` in 26.x; before that the fields `x`/`z`.
- Registries: `getValue`/`getOptional`/`get(Identifier)` changed names across 1.21.2; use what compiles.
- `ServerChunkCache.updateChunkForced(ChunkPos, boolean)` and `getChunkNow`: in 1.21 the forced-chunk call may
  be `ServerLevel.setChunkForced` (it must not block: keep the window approach).
- **World creation**: `LevelSettings(name, GameType, DifficultySettings, allowCommands, WorldDataConfiguration)` is
  `LevelSettings(name, GameType, hardcore, Difficulty, allowCommands, GameRules, WorldDataConfiguration)` before
  26.x. `WorldOpenFlows.createFreshLevel` and `WorldPresets.createNormalWorldDimensions` exist in 1.21 with the
  same shape.
- **Game rules**: 26.x keeps them in `net.minecraft.world.level.gamerules` with snake_case ids. The exporter
  reads them that way (`visitGameRuleTypes`); the builder only uses `/gamerule`, which `HubVersions.ruleName`
  translates. The exporter is only run on the newest version.
- **Time and spawn**: the builder uses `/time set`, `/weather clear`, `/difficulty` and
  `/setworldspawn x y z yaw` (with retries without the rotation). The exporter uses `level.getOverworldClockTime()`
  and `level.getRespawnData()` (26.x only, export side).
- **Signs**: `SignText(List, List, DyeColor, boolean)` and `SignBlockEntity.setText(SignText, SignTextSlot)` are
  26.3; up to 26.2 it is `SignText(Component[], Component[], DyeColor, boolean)` and `setText(SignText, boolean front)`
  (also `SignText.setMessage`). Used in `HubBuilder` (filling signs), `HubExport` and `OrbitHubFilter.line`, and in
  the older dojo code (`HubRoom`, `OrbitGallery`, `Training.openTextEdit`).
- **Block entity NBT**: `TagParser.parseCompoundFully`, `loadCustomOnly`, and the `ValueInput`/`ValueOutput`
  save API of 1.21.6+; before 1.21.6 it's `loadCustomOnly(CompoundTag, HolderLookup.Provider)`.
- **Items**: `ItemStack.CODEC` with `registries.createSerializationContext(JsonOps.INSTANCE)` and
  `DataComponentType.codec()` work from 1.20.5 on. Components newer than the version (unknown ids) are skipped
  one by one, so an item keeps the rest.
- **Progress screen**: `ProgressScreen` rendering moved to `extractRenderState` in 26.x; older versions override
  `render`. It must stay a non-pause screen so the integrated server keeps ticking.
- **Kit code**: `OrbitStock` and `Loadout` name `Items.NETHERITE_SPEAR`, `COPPER_*`, `Enchantments.LUNGE`,
  `BLUE_EGG` and so on directly. These don't compile on versions without them: replace them with lookups by id
  (or drop those entries) on the older branch. The hub's chests come from the data, not from these lists, so the
  hub itself needs no change.
- `OrbitBuildTool` (game test) builds a hub world from those lists; it is 26.3-only. Don't port it.
- After porting, run `orbit` on the older version. The "hub data" check shows "left out" lines for what that
  version lacks (expected); the hub must open, kits 1 to 25 and 27 to 32 must equip, and the screenshots must look
  like the 26.3 ones apart from the swapped blocks.
