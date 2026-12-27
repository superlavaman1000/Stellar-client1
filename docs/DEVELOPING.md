# Developing Stellar Client

How to run, build and release the Stellar Launcher, the Stellar mod and Stellar Social.
Players don't need any of this: see the [README](../README.md) to download Stellar.

## Stellar Launcher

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
0. Write what changed for players in `docs/releases/<version>.md` (short, plain words). The Release workflow puts it on the release page under a standard "what to download" note.
3. The Release workflow builds the mod jar and the installer and publishes both to GitHub Releases. Installed launchers pick up the update automatically.

Launcher data lives in `%APPDATA%\Stellar Launcher` (instances, downloads, settings).

For a local mod build, run `gradlew build` and start the launcher with `STELLAR_MOD_JAR=<path to the jar>` (developer builds only); otherwise it downloads the mod from the newest release.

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
- **Stellar Chat:** timestamps, stacked repeats, mention alerts, clickable coordinates that make waypoints, `:emoji:` shortcodes, optional player heads in front of player messages (Minecraft 1.21.9 and newer) and a chat history of 100 to 1000 lines.
- **Stellar Social:** friends, parties, direct messages and joining friends' servers (`/stellar friend`, `/stellar party`, `/stellar msg`).
- **PvP:** custom crosshair, hit color, kill effects, and combo, reach, kill streak and fight timer readouts.
- **No Fog and Clear Water:** no rain, Nether, End, boss, lava or powder snow fog, and see far underwater right away without the blue tint. Blindness and Darkness keep their fog, since hiding it would be unfair.
- **Shield Colors:** shields show their state: green when ready, red the moment an axe disables them (yours, and other players' if you switch it on), optional colours for raising and blocking, a fade back as the cooldown ends, a grey texture for clean colours, and your hotbar and banner shields coloured too.
- **PvP Optimizer:** a lower fire overlay so you can see, and no explosion particles or smoke.
- **Ability Keys:** keys (with Ctrl, Shift or Alt if you like) that run server commands such as /ability 1: send one, cycle through several, send them all in a row, or type one into chat; %x% %y% %z% %name% %target% are filled in.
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

Stellar players get a star in front of their name on nametags and in the tab list, in their rank's colour, plus one special badge (Founder, Developer, Tester, Creator, Bug Hunter, Contributor, Tournament Champion, Staff, OG) if they have one. Ranks and badges are listed in [data/badges.json](../data/badges.json), keyed by Minecraft UUID (best) or name. Edit that file and push: clients download it from GitHub, so no release is needed. The badge icons are pixel art in [tools/badges/BadgeFont.java](../tools/badges/BadgeFont.java); run `java tools/badges/BadgeFont.java` after changing them. Until Stellar Social is online, other players only get a star if they're listed.

### Server rules

Some servers forbid features: Hypixel doesn't allow Freelook or players and mobs on a minimap. [data/server-rules.json](../data/server-rules.json) lists them; on a listed server Stellar switches those features off, says so, and turns them back on when you leave. Like the badges, the file is downloaded from GitHub, so a new rule reaches everyone without a release.

`off` takes module ids and the parts in `ServerRules.PARTS`: `minimap_radar`, `minimap_caves` and `crystal_optimizer`. Only add what you read on the server's own rules page, and put the page in `source`, the day you read it in `read` and the words in `quote`. No guesses and no second-hand lists; leave a server out when its page won't open. `npm test` in `launcher/` checks the file (valid JSON, known ids, a source for every server).

The Crystal Optimizer is off by default. The first time a preset, profile or shared config wants it on, Stellar explains that some servers forbid it and asks; the answer is kept in `config/stellar.json` (`asked`), never in profiles or shared configs.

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
