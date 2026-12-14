# ✦ Stellar Client

**Light Years Ahead.**

A PvP-focused Minecraft client built on Fabric. Clean HUD, smooth performance and a premium space look.

- **Minecraft:** 26.3 (more versions planned)
- **Loader:** Fabric Loader 0.20.1+ with Fabric API
- **Java:** 25

## Features

HUD modules, each drawn on rounded, transparent dark panels:

| Module | What it shows |
|---|---|
| FPS | Frames per second |
| CPS | Left and right clicks per second |
| Coordinates | Block X, Y, Z and the direction you're facing |
| Keystrokes | WASD, mouse buttons with CPS, and space; keys light up purple while held |
| Potion Effects | Active effects with level and time left (turns red in the last 10 s) |
| Armor Status | Worn armor and held item with durability, colored green → yellow → red |

The HUD hides with F1 and while the F3 debug screen is open.

**Performance:** Stellar Client works alongside [Sodium](https://modrinth.com/mod/sodium) and [Lithium](https://modrinth.com/mod/lithium). Install them next to Stellar for the biggest FPS boost.

## Settings

Settings are saved to `.minecraft/config/stellar.json`:

```json
{
  "modules": {
    "fps": { "enabled": true, "x": 4, "y": 4 },
    ...
  }
}
```

- `enabled`: turn a module on or off.
- `x`, `y`: position in GUI pixels. A **negative** `x` counts from the right edge and a negative `y` from the bottom, so `"x": -4` sits 4 px from the right.

An in-game menu for moving and toggling modules is planned.

## Building

Requires JDK 25.

```
gradlew build       # mod jar ends up in build/libs/
gradlew runClient   # launch Minecraft with the mod for testing
```

## Project layout

```
src/main/java/com/stellarclient/
  StellarClient.java        entry point
  config/StellarConfig.java saves and loads stellar.json
  hud/StellarHud.java       registers the HUD and draws enabled modules
  hud/HudModule.java        base class for every HUD element
  hud/Theme.java            brand colors and panel drawing
  hud/modules/              one class per HUD module
```

## Brand

| | |
|---|---|
| Logo | Four-pointed star with an orbital ring |
| Primary | Cosmic purple `#8B5CF6` |
| Secondary | Electric blue `#38BDF8` |
| Background | Midnight black `#09090F` |
| Accent | Pure white `#FFFFFF` |
