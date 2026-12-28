# Stellar on many Minecraft versions

One source tree (`src/`) builds one Stellar jar per **family** of Minecraft versions, with
[Stonecutter](https://stonecutter.kikugie.dev) (0.10.1). Stonecutter only runs at build time: it turns
version comments in the code on or off for each family and nothing of it ends up in the jars.

`src/` is always written for **26.3**, the default family. The other families are built from copies of
`src/` that Stonecutter writes to `versions/<family>/build/generated/stonecutter/`.

## Families

One jar per family. A jar is built against the **oldest** Minecraft of its family with the newest Fabric API
for that Minecraft, and its `fabric.mod.json` lets it load on every version of the family.

| Family (folder) | Minecraft versions | Built against | Fabric API | Java | Loom | Status |
|---|---|---|---|---|---|---|
| `26.4` | 26.4, 26.4.1 | 26.4 | 0.169.4+26.4 | 25 | fabric-loom | ported (notes below) |
| `26.3` | 26.3 | 26.3 | 0.169.0+26.3 | 25 | fabric-loom | **default**, ported |
| `26.2` | 26.2 | 26.2 | 0.161.2+26.2 | 25 | fabric-loom | ported (docs/port/26.2.md) |
| `26.1` | 26.1, 26.1.1, 26.1.2 | 26.1.2 | 0.155.5+26.1.2 | 25 | fabric-loom | ported (docs/port/26.1.md) |
| `1.21.11` | 1.21.11 | 1.21.11 | 0.141.7+1.21.11 | 21 | fabric-loom-remap | ported (docs/port/1.21.11.md) |
| `1.21.9` | 1.21.9, 1.21.10 | 1.21.9 | 0.134.1+1.21.9 | 21 | fabric-loom-remap | ported (docs/port/1.21.9.md) |
| `1.21.6` | 1.21.6, 1.21.7, 1.21.8 | 1.21.6 | 0.128.2+1.21.6 | 21 | fabric-loom-remap | ported (docs/port/1.21.6.md) |
| `1.21.5` | 1.21.5 | 1.21.5 | 0.128.2+1.21.5 | 21 | fabric-loom-remap | ported (docs/port/1.21.5.md) |
| `1.21.4` | 1.21.4 | 1.21.4 | 0.119.4+1.21.4 | 21 | fabric-loom-remap | ported (docs/port/1.21.4.md) |
| `1.21.2` | 1.21.2, 1.21.3 | 1.21.2 | 0.106.1+1.21.2 | 21 | fabric-loom-remap | ported (docs/port/1.21.2.md) |
| `1.21` | 1.21, 1.21.1 | 1.21 | 0.102.0+1.21 | 21 | fabric-loom-remap | ported (docs/port/1.21.md) |

Why these splits: 1.21.11 is on its own because spears exist from 1.21.11 on; 26.1 and newer ship
unobfuscated (plain `fabric-loom`), 1.21.x is obfuscated and builds with `fabric-loom-remap` and Mojang's
official mappings (`loom.officialMojangMappings()`), so the names in `src/` line up on every family. Both Loom
variants are the same plugin jar (Loom 1.19), picked per family in `build.gradle`.

Everything a family needs is in its own `versions/<family>/gradle.properties`:

```properties
minecraft_version=26.4            # what it compiles against
fabric_api_version=0.169.4+26.4
java_version=25                   # 21 on 1.21.x; also sets the mixin compatibility level
stellar.mc_range=~26.4            # fabric.mod.json "minecraft" of the jar
stellar.mc_versions=26.4,26.4.1   # what the launcher offers this jar for
stellar.ported=true               # part of every build
stellar.mixins.exclude=           # mixins left out of this family (comma separated class names)
```

Jars are named after their family: `build/libs/stellar-client-0.10.5+mc26.3.jar`,
`stellar-client-0.10.5+mc1.21.9.jar` and so on, all in the one `build/libs/` at the top of the repo. The
mod's own version (in `fabric.mod.json`, what the game and Stellar Social see) stays `0.10.5`.

## Building

- `gradlew build`: every family with `stellar.ported=true` (plus the active one). Unported families are left
  out, so they never break the build.
- One family only: `gradlew :26.4:build` (or `:26.4:compileJava` to see just the compile errors).
- An unported family: add `-Pstellar.families=1.21.5` (several: `-Pstellar.families=1.21.5,26.2`, all:
  `-Pstellar.families=all`), e.g. `gradlew :1.21.5:compileJava -Pstellar.families=1.21.5`.
- Game tests: `gradlew runClientGameTest` runs the active family (26.3) only. Another family:
  `STELLAR_GAMETEST_MC=26.4 gradlew runClientGameTest` (with the agents' queue script:
  `bash gt-run.sh STELLAR_GAMETEST_ONLY=pets STELLAR_GAMETEST_MC=26.4`), or `gradlew :26.4:runClientGameTest`.
  26.3 runs in `build/run/clientGameTest/`, other families in `build/run/clientGameTest-<family>/`.
- Fabric's client game tests start with Fabric API for 1.21.4. A family without them sets
  `stellar.client_gametests=false` and has a smoke test instead: 1.21.2 runs
  `gradlew :1.21.2:runClientSmoke -Pstellar.families=1.21.2` (screenshots in `build/run/clientGameTest-1.21.2/`).
- Compile errors of a non-active family point at `versions/<family>/build/generated/stonecutter/main/java/...`.
  The line numbers are the same as in `src/`: fix the line in `src/`, not in the generated copy.

## Writing version-specific code

Stonecutter conditions are comments, so `src/` stays plain 26.3 Java that compiles as it is.

```java
//? if >=26.4 {
/*graphics.extractRenderState(g);
*///?} else
super.extractRenderState(g, mouseX, mouseY, partialTick);
```

- The code that is active for 26.3 is plain code; code for other families is inside `/* */`. Stonecutter
  swaps them when it builds (or switches to) another family.
- One line: `//? if <1.21.11` before a line. A block: `//? if <1.21.11 {` ... `//?}`. Chains: `//?} elif <1.21.5 {`,
  `//?} else {`. Operators: `<`, `<=`, `>`, `>=`, `=`, `!=`, `~` (same minor), `&&`, `||`, `!`.
- Conditions compare the version a family is **built against** (the "Built against" column), so a family is
  named by its oldest version: `//? if >=1.21.9` covers the 1.21.9 family (1.21.9 and 1.21.10).
- Keep conditions **local to the lines that change**: wrap the one call or the one import, not the method or the
  file. Several families are ported at the same time, and small conditions on different lines merge cleanly.
- Write the newest-first chain at a spot only once; when two families need different code at the same line,
  extend the one chain (`//? if >=26.4 {` ... `//?} elif <1.21.5 {` ... `//?} else`) instead of nesting.
- A whole class that can't exist on a family (its Minecraft class doesn't exist there): wrap the file body in
  `//? if >=1.21.11 {` ... `//?}` (it compiles to nothing there) and, if it is a mixin, list it in
  `stellar.mixins.exclude` of that family.
- Pure renames (a class moved package, a method renamed) are global string replacements in `build.gradle`
  (the `stonecutter { replacements ... }` block, one block per version range), so the sites stay untouched.
  A replacement `a -> b` turns a into b for the matching families and b into a for the others, so `b` must
  never appear in `src/` (use a full import line or a fully qualified name, not a common word).
- Small helpers that only one family range needs go in `com.stellarclient.compat`, with the whole file body
  inside a condition so other families don't compile them.
- Features a version doesn't have get one check each, in one place: e.g. Practice is
  `PracticeWorld.available()` (true everywhere today; the title screen, the Practice screen and the launcher's
  Practice button all go through `PracticeWorld.open()`, which checks it); spears are 1.21.11 and newer.

## Switching the active version

Editing for a family is easier when `src/` shows its code. Switch with `gradlew "Set active project to 26.4"`
(the family must be in the build: ported, or `-Pstellar.families=...`). This rewrites the comments in `src/`
and the `stonecutter.active` line in `stonecutter.gradle`. **Before committing, switch back:**
`gradlew "Reset active project"` (back to 26.3). Commit `src/` in the 26.3 state only.

## Porting a family (checklist)

1. Branch from main. Work in `versions/<family>/` and `src/` only; don't touch other families' folders.
2. Compile it: `gradlew :<family>:compileJava -Pstellar.families=<family> -q --continue`. Javac shows every
   error (`-Xmaxerrs` is raised). Group them: renames go in `build.gradle` replacements, real API changes get
   local `//? if` conditions in `src/`.
3. Mixins whose target method changed: fix the descriptor with a condition on the `@At`/`method` line. Mixins
   whose target class doesn't exist: wrap the file and add it to `stellar.mixins.exclude`.
4. Also compile the game tests: `gradlew :<family>:compileGametestJava -Pstellar.families=<family>`.
5. Check 26.3 is unchanged: `gradlew :26.3:build` must still pass, and the 26.3 jar must behave the same.
6. Run the game in your family: `STELLAR_GAMETEST_MC=<family> STELLAR_GAMETEST_ONLY=title gradlew
   runClientGameTest` (also `pets`, `hats`, `hudqa`, `orbit`; `STELLAR_GAMETEST_MC` also brings an unported family
   into the build) and look at the screenshots in `build/run/clientGameTest-<family>/`. 26.4 starts on Vulkan,
   where the tests' window resizing loses the GPU device; run it on OpenGL like 26.3:
   `ORG_GRADLE_PROJECT_graphicsBackend=opengl` (or `-PgraphicsBackend=opengl`).
   Two runner problems that are not Stellar's: on 26.1 and 26.2 a test can hang when its world closes (docs/port/26.1.md),
   and long tests can stop with "Network synchronizer in invalid state". For the second, run again with
   `JAVA_TOOL_OPTIONS=-Dfabric.client.gametest.disableNetworkSynchronizer=true`.
   Mixins only fail when the game starts ("@Shadow field ... was not located", or an injection that silently
   finds nothing): check every `method =`, `@At(target = ...)`, `@Shadow` and `@Accessor` name against the
   family's Minecraft classes (`javap -p -c` on the jar in `~/.gradle/caches/fabric-loom/<version>/`), not just
   that it compiles. Lambda targets (`lambda$createPauseMenu$10`) are numbered by the compiler and move between
   versions.
7. When it compiles and runs: set `stellar.ported=true` in `versions/<family>/gradle.properties`, update the
   table above (status) and the launcher's family list if needed (`launcher/src/main/stellar-versions.js`).
8. Commit with `src/` in the 26.3 state (run `gradlew "Reset active project"` if you switched).

## Adding a new Minecraft version

- A new patch of an existing family (e.g. 26.4.2): widen `stellar.mc_range` and add it to `stellar.mc_versions`
  of that family, and to the launcher's list. Test it in game.
- A new family: make `versions/<family>/gradle.properties` (copy the nearest one), add the family to the list in
  `settings.gradle` and to the launcher's list, then port it as above. To make it the default, set it in
  `stonecutter.gradle` (`stonecutter.active`), `vcsVersion` in `settings.gradle`, switch `src/` to it and
  change `DEFAULT_VERSION` in `launcher/src/main/stellar-versions.js`.

## The launcher

The Stellar Client profile has a version picker (Home, next to Launch). Every Minecraft version from 1.21 to
the newest is listed; versions without a Stellar build yet show as "coming soon". Picking one installs that
family's Stellar jar, the Fabric Loader, Fabric API, the performance mods and ViaFabricPlus for that version, and
moves the other mods to their builds for it (or turns them off when they have none). Worlds are never touched,
but a world opened in a newer Minecraft can't be opened in an older one again; the picker says so. Releases
attach one jar per family (`stellar-client-<version>+mc<family>.jar`); the launcher picks the one for the chosen
version (an un-suffixed jar counts as 26.3, for older releases). If the newest release has no jar for a version,
an older release that has one is used. In developer mode the jar for the chosen version comes from `build/libs/`
(the newest one whose `fabric.mod.json` takes that version, never just the newest jar).

The version list is `FAMILIES` in `launcher/src/main/stellar-versions.js`; keep it in step with
`stellar.mc_versions`. A version shows as available when a jar for it is on the PC or in a GitHub release.
The release workflow uploads the 26.3 jar first: launchers from before the picker take the first Stellar jar of a
release. Tests: `launcher/test/stellar-versions.test.js`.

## 26.4 port notes

What changed from 26.3 to 26.4, and where it is handled (examples for the other ports):

- GUI draws take a `GuiPipeline` instead of a `RenderPipeline`; `RenderPipelines` moved and lost its `GUI_*`
  constants; pipelines compile on demand per render pass. Renames are string replacements in `build.gradle`,
  `compat/RenderPipelines.java` gives `GUI`/`GUI_TEXTURED`, and `ui/render/UiPipelines.java` builds its shape
  pipelines as `GuiPipeline.of(...)`.
- Textures: `DynamicTexture`/`AbstractTexture` are gone (texture providers). `compat/DynamicTexture.java` keeps
  Stellar's uses working; uploads go through `NativeImage.writeToGpuTexture`. `OverlayTexture` closes its GPU
  texture after upload, so Hit Color keeps its own copy (`OverlayTextureMixin`, `HitColorModule`).
- Screens: `extractRenderState(g)` / `extractBackground(g)` without mouse arguments (`g.mouseX()`,
  `g.mouseY()`, `g.partialTicks()`). `UiScreen` bridges both; mixins into screen methods take `(g, ci)`.
- HUD: Fabric's `HudElement` is `extractRenderState(g)` + `update(delta)`; `compat/HudElementRegistry.java`
  keeps Stellar's layer code as it is.
- Smaller ones: `Mth.clamp` gone, `forUI` sounds take a `Holder`, `KeyEvent` has a `repeat` flag, dye colours
  are `CommonColors.TEXTURE_TINT_COLORS`, `Camera.getFogType()`, `FormattedText.visitUnbounded`,
  `BlocksAttacks.resolveBlockedDamage` returns an `Optional`, command arguments must be Minecraft's own
  (`IntegerArgument`/`StringArgument`, brigadier's types are refused), `Commands` builds its dispatcher in the
  constructor (`mixin/dojo/CommandHook.java`), the tab list's body moved to `extractContents`, the container
  slot highlight is drawn by slot widgets (Inventory Style keeps vanilla's highlight on 26.4).
- The Orbit hub world (a 26.3 save) opens on 26.4: Minecraft upgrades it. The Orbit add-on jars are built for 26.3
  and are not part of 26.4 runs.

## Survey of the unported families

A first compile of every family with the 26.4 port in (`gradlew :<family>:compileJava -Pstellar.families=<family>`).
Counts are unique javac errors; they are a floor, because javac reports type errors only after the missing
packages are fixed. The busiest packages are in brackets.

| Family | Errors | Files | Main breakage |
|---|---|---|---|
| `26.2` | 107 | 39 | ui 36, mixin 26, gui 10. Rendering API one step older: `com.mojang.renderpearl.api.*` (pipelines, textures, vertex formats) is not there yet, `InputConstants.isKeyDown`, `OptionsScreen` constructor, `submitModel` arguments. Closest to 26.3: mostly replacements plus compat helpers. |
| `26.1` | 292 | 108 | gui 49, ui 44, practice 36, mixin 34. As 26.2, plus no `gui.screens.friends` (the friends overlay in the pause screen), older `PlayerRenderState`, `EntityTypes`. |
| `1.21.11` | 850 | 179 | ui 121, mixin 93, gui 87, hud 73, practice 65, social 50. Obfuscated (remap Loom). No `keymapping.v1` Fabric module, no `renderer.state.level`/`state.gui` packages, no `LevelRenderEvents`, older texture upload. Spears exist. |
| `1.21.9` | 1126 | 204 | ui 144, mixin 114, gui 101, cosmetics 90. As 1.21.11, plus no `renderer.rendertype`, `client.model.player`, `gizmos`, vehicle packages split differently. No spears. |
| `1.21.6` | 1456 | 232 | ui 214, mixin 191, cosmetics 131. As 1.21.9 with older entity/model rendering (cosmetics, pets, hats). |
| `1.21.5` | 1524 | 233 | as 1.21.6; the GUI is not yet render-state based (immediate drawing). |
| `1.21.4` | 1629 | 238 | as 1.21.5; item models and equipment assets differ. |
| `1.21.2` | 1662 | 239 | as 1.21.4; `EquipmentClientInfo`/`ClientAsset` missing. |
| `1.21` | 1794 | 248 | as 1.21.2, plus no `net.minecraft.client.input` (key and mouse events are raw ints) and no `renderer.entity.state`. |

What that means per subsystem, for every 1.21.x family:

- **UI toolkit** (`ui/`, `gui/`): drawing goes through `GuiGraphicsExtractor` and render states from 26.x; 1.21.x
  needs a compat layer for `Paint`/`UiPipelines` (plain `GuiGraphics` draws, no custom shape pipeline before
  the pipeline API: fall back to `Paint`'s rectangle path, which exists for drivers without the shaders).
- **Mixins**: most screen and HUD mixins target methods whose names and arguments differ; expect a condition on
  almost every `method =`/`@At`. Some need `stellar.mixins.exclude`.
- **Cosmetics, pets, hats, emotes**: built on the 26.x submit/render-state pipeline; older families need their
  own rendering path or are left out (a feature check in one place, like `PracticeWorld.available()`).
- **Input**: 1.21 to 1.21.8 have no `KeyEvent`/`MouseButtonEvent`; key bindings need the older Fabric API.
- **Practice / Orbit**: the bundled hub map is a 26.3 save. Minecraft can't load a world from a newer version,
  so families before 26.3 need their own export of the map (or `PracticeWorld.available()` false there). Spears
  (1.21.11 and newer) must not be in the kits before 1.21.11.
- **Social, launcher bridge, settings**: mostly plain Java; their errors come from the UI they draw.

Order that keeps the work smallest: 26.2, then 26.1 (shared with 26.2), then 1.21.11, then down the 1.21 line,
each family reusing the previous one's conditions (`//? if <1.21.11`, `//? if <1.21.9` ...).
