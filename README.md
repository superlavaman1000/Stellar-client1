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

- **Play Stellar Client:** one button sets up Minecraft 26.3 + Fabric + Fabric API + the Stellar mod + performance mods (Sodium, Lithium, FerriteCore, EntityCulling, ImmediatelyFast, whichever have a 26.3 build), then launches.
- **Library:** any number of instances (profiles), each with its own Minecraft version (any release or snapshot), vanilla or Fabric, and its own mods, worlds and settings.
- **Browse:** search Modrinth for mods (installed with their required dependencies), modpacks (each becomes a new instance), resource packs and shaders (Iris is added automatically with the first shader pack).
- **Downloads everything itself:** Minecraft, libraries, assets and the right Java version from Mojang. Players don't need Java installed.
- **Accounts:** Microsoft sign-in with several accounts and quick switching. Playing needs a signed-in account; only developer mode (running from source with `npm start`) can continue offline.
- **Mod management:** turn mods on and off, check Modrinth for updates and update all at once.
- **Stellar Diagnostics:** when the game crashes it reads the crash report and log, explains what went wrong in plain words and offers a one-click fix. "Get share link" uploads the game output to mclo.gs (after asking, with sign-in tokens and the Windows user name hidden) and copies the link.
- **Friends:** your Stellar friends list, requests, direct messages and party, shared with the game. Join starts Minecraft straight into the server a friend is playing on.
- **Discord status:** "In the Stellar Launcher" and "Playing Minecraft 26.3" (with the server, when known) on your Discord profile. Can be turned off in Settings.
- **What's new:** the Home page's news cards come from [data/news.json](data/news.json); edit and push it, no release needed. Offline, the launcher shows its built-in list.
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

### Microsoft sign-in

Sign-in uses the "Stellar Client" app registration in Microsoft Entra (client ID in `launcher/src/main/auth-config.js`, public, not a secret). Minecraft accepts its tokens once Mojang approves the app (requested at aka.ms/mce-reviewappid); until then Microsoft sign-in works but the Minecraft step is refused.

### Discord status

Rich Presence needs the "Application ID" of a Discord application (discord.com/developers/applications, named "Stellar Client" so Discord shows that name). Paste it into `DISCORD_CLIENT_ID` in `launcher/src/main/discord.js`; while it's empty, Discord status does nothing. `STELLAR_DISCORD_CLIENT_ID` overrides it for testing.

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

There are 30+ more HUD modules (ping, speed, combo, reach, totem pops, cooldowns, waypoints, nether coordinates and more) in the Right Shift menu.

Beyond the HUD:

- **Stellar Practice:** fight a player-shaped bot in your own practice world. 6 kits (Sword, Axe, Mace, UHC, Netherite, Totem), 4 bot levels and 6 themed arenas. Start it from the launcher's Practice button, the menu or `/stellar practice`.
- **Stellar Statistics:** kills, deaths, KDR, combos, accuracy, playtime, distance, FPS and ping, per session and all-time, with a summary when you leave.
- **Stellar Insights:** a report after every fight: a hit timeline, accuracy, misses, crits, lost combos, damage and tips, compared to your usual (`/stellar insights`).
- **Stellar Workshop:** browse, install and share HUD layouts, crosshairs, themes and whole configs.
- **Stellar Sync:** back up your settings, profiles, waypoints, wardrobe and statistics to your account and restore them on another PC.
- **Stellar Studio:** a screenshot gallery with a large preview, copy to clipboard, open and delete. New screenshots get [Copy] and [Studio] buttons in chat.
- **Stellar Chat:** timestamps, stacked repeats, mention alerts, clickable coordinates that make waypoints, and `:emoji:` shortcodes.
- **Stellar Social:** friends, parties, direct messages and joining friends' servers (`/stellar friend`, `/stellar party`, `/stellar msg`).
- **PvP:** custom crosshair, hit color, kill effects, and combo, reach, kill streak and fight timer readouts.
- **No Fog and Clear Water:** no rain, Nether, End, boss, lava or powder snow fog, and see far underwater right away without the blue tint. Blindness and Darkness keep their fog, since hiding it would be unfair.
- **PvP Optimizer:** your shield turns green when it's ready and red while an axe has it disabled, a lower shield and fire overlay so you can see, and no explosion particles or smoke.
- **Inventory Tools:** shulker box previews, durability percentages, and a second press before dropping valuable items.
- **World:** waypoints (`/stellar waypoint`), death waypoints and nether coordinate conversion.
- **Minimap and world map:** a minimap with cave mode (underground and in the Nether it shows the caves at your level), player faces, mobs, waypoints, a chunk grid, zoom keys (= and -) and coordinates, facing, biome and time under it. Waypoint Markers show your waypoints in the world with their distance and a beacon beam in their colour (switch beams off for all waypoints in the module, or for one in its editor). The world map (M) has Overworld, Nether and End tabs, a waypoint list, follow (F), a grid (G), slime chunks (S), and the biome, height and chunk under the cursor. The waypoint editor has the name, exact coordinates (or Here), dimension, a 36-colour palette or any hex colour, 12 icons, and switches for showing the waypoint, its beam and its name marker, with a live preview.
- **Slime chunks:** on the world map (S) and the minimap (setting). In singleplayer Stellar reads the seed itself; for a server, type the seed in on the world map or with `/stellar seed <seed>`.
- **Stellar Boost, Focus, Orbit and Streamer Mode:** a one-click performance optimizer, a distraction-free competitive mode, a radial quick menu (hold Z), and hiding of servers, coordinates and names.

**Performance:** Stellar Client works alongside [Sodium](https://modrinth.com/mod/sodium) and [Lithium](https://modrinth.com/mod/lithium). Install them next to Stellar for the biggest FPS boost. On first start, if your video settings are still Minecraft's defaults, Stellar Boost applies the preset that suits your PC (the title screen shows which, with Undo).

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

Open **Wardrobe** from the Stellar menu or the title screen's Customize button to try on capes on a live, spinnable preview of your player, in a world or straight from the main menu. There are 21 picture capes (Koi, Fuji, Abyss, Polar Sky, Holiday Kitten, Ronin, Night Shift...).

Your outfit is saved to `config/stellar/wardrobe.json`. For now cosmetics show on your own player; other Stellar players will see them once the Stellar cosmetics server is online. Turn them off with the **Cosmetics** module.

### Badges

Stellar players get a star in front of their name on nametags and in the tab list, in their rank's colour, plus one special badge (Founder, Developer, Tester, Creator, Bug Hunter, Contributor, Tournament Champion, Staff, OG) if they have one. Ranks and badges are listed in [data/badges.json](data/badges.json), keyed by Minecraft UUID (best) or name. Edit that file and push: clients download it from GitHub, so no release is needed. The badge icons are pixel art in [tools/badges/BadgeFont.java](tools/badges/BadgeFont.java); run `java tools/badges/BadgeFont.java` after changing them. Until Stellar Social is online, other players only get a star if they're listed.

### Server rules

Some servers forbid features: Hypixel doesn't allow Freelook or players and mobs on a minimap. [data/server-rules.json](data/server-rules.json) lists them; on a listed server Stellar switches those features off, says so, and turns them back on when you leave. Like the badges, the file is downloaded from GitHub, so a new rule reaches everyone without a release.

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

### Making a picture cape

1. Turn any picture into a cape face (160 x 256, cropped to the cape's 5:8 shape):
   `java tools/capes/CapeFace.java my-art.png src/main/resources/assets/stellar/textures/cosmetics/capes/my_cape.png`
   (add `x y w h` to crop a rectangle first). The source pictures for the current capes are in `art/capes/`.
2. Add a line to `Cosmetic.java`: `MY_CAPE("My Cape", Slot.CAPE, Rarity.EPIC, "What it shows.", "my_cape"),`
