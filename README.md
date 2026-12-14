# ✦ Stellar Client

**Light Years Ahead.**

A PvP-focused Minecraft client with its own launcher. Clean HUD, smooth performance and a premium space look.

This repo has two parts:

| Part | Folder | What it is |
|---|---|---|
| **Stellar Launcher** | [`launcher/`](launcher/) | The desktop app players open: profiles, downloads, mods, modpacks, Play |
| **Stellar mod** | repo root (`src/`) | The in-game part: HUD and PvP features (Fabric mod) |
| **Stellar Social** | [`server/`](server/) | Friends, parties, messages and cosmetics sync (Node.js WebSocket server) |

## Stellar Launcher

An Electron app in the style of the Modrinth App:

- **Play Stellar Client:** one button sets up Minecraft 26.3 + Fabric + Fabric API + the Stellar mod + Sodium and Lithium, then launches.
- **Library:** any number of instances (profiles), each with its own Minecraft version (any release or snapshot), vanilla or Fabric, and its own mods, worlds and settings.
- **Browse:** search Modrinth for mods (installed with their required dependencies) and modpacks (each becomes a new instance).
- **Downloads everything itself:** Minecraft, libraries, assets and the right Java version from Mojang. Players don't need Java installed.
- **Accounts:** Microsoft sign-in with several accounts and quick switching (offline test mode until the Azure app is set up).
- **Mod management:** turn mods on and off, check Modrinth for updates and update all at once.
- **Stellar Diagnostics:** when the game crashes it reads the crash report and log, explains what went wrong in plain words and offers a one-click fix.
- **Friends:** your Stellar friends list, requests, direct messages and party, shared with the game.
- **Automatic updates:** the installed launcher updates itself from GitHub Releases, and the Stellar mod is downloaded fresh from the newest release before each launch.
- **Java performance:** tuned G1 (default) or ZGC garbage collector flags to cut stutters.

Run it:

```
cd launcher
npm install
npm start
```

Build the Windows installer (`launcher/dist/Stellar-Launcher-Setup-<version>.exe`):

```
cd launcher
npm run dist
```

### Releasing

1. Set the same version in `gradle.properties` (`mod_version`) and `launcher/package.json`.
2. Commit, then tag and push: `git tag v0.9.0 && git push origin v0.9.0`.
3. The Release workflow builds the mod jar and the installer and publishes both to GitHub Releases. Installed launchers pick up the update automatically.

Launcher data lives in `%APPDATA%\Stellar Launcher` (instances, downloads, settings).

The Stellar profile copies the mod from `build/libs/`, so run `gradlew build` first. Later the launcher will download it from this repo's releases.

### Microsoft sign-in (to do)

Playing online needs a Microsoft account sign-in. That requires an Azure app registration plus Mojang's approval for Minecraft API access, which has to be requested by the project owner.

## Stellar mod

- **Minecraft:** 26.3 (more versions planned)
- **Loader:** Fabric Loader 0.20.1+ with Fabric API
- **Java:** 25

### Features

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

### Settings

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

Press **Right Shift** in game to open the Stellar menu: toggle and configure every module, edit the HUD layout, switch profiles and open the Wardrobe.

### Cosmetics

Open **Wardrobe** from the Stellar menu to try on cosmetics on a live, spinnable preview of your player. One cosmetic per slot:

| Slot | Cosmetics |
|---|---|
| Capes | Stellar Cape, Astral Cape (animated galaxy), Supernova Cape |
| Head | Eclipse Halo, Solar Crown, Founder's Crown, Lunar Eclipse |
| Back | Nebula Wings (flap as you move), Event Horizon (rotating black hole) |
| Around you | Orbit (planets circling you) |
| Particles | Comet Trail, Starfall |

Your outfit is saved to `config/stellar/wardrobe.json`. For now cosmetics show on your own player; other Stellar players will see them once the Stellar cosmetics server is online. Turn them off with the **Cosmetics** module.

### Building

Requires JDK 25.

```
gradlew build       # mod jar ends up in build/libs/
gradlew runClient   # launch Minecraft with the mod for testing
```

### Project layout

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
