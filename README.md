# ✦ Stellar Client

**Light Years Ahead.**

A fast, clean Minecraft client for everyday play: a customizable HUD, a minimap and world map, waypoints, zoom, chat upgrades, cosmetics, PvP tools and performance mods set up for you, all from one launcher.

### [⬇ Download Stellar Launcher for Windows](https://github.com/superlavaman1000/Stellar-client1/releases/latest)

Download **Stellar-Launcher-Setup-&lt;version&gt;.exe** from the latest release and run it. (The `.jar` there is the in-game mod; the launcher downloads it for you.)

## Requirements

- Windows 10 or 11, 64-bit
- Minecraft: Java Edition, signed in with your Microsoft account
- An internet connection for the first setup. You don't need Java installed: the launcher downloads the right version.

Stellar plays **Minecraft 26.3** with Fabric.

## What you get

**The launcher**

- **One Play button:** sets up Minecraft 26.3, Fabric, the Stellar mod and performance mods (Sodium, Lithium, FerriteCore, EntityCulling, ImmediatelyFast) and starts the game.
- **Library:** extra profiles for any Minecraft version, vanilla or Fabric, each with its own mods, worlds and settings.
- **Browse:** mods, modpacks, resource packs and shaders from Modrinth, installed with everything they need. **PvP Styles** lists the mods and packs players use for each PvP style.
- **Updates itself** and keeps the Stellar mod up to date.
- **Keeps your game running** when you close the launcher, tries stalled downloads again, and starts installed versions without internet.
- **Crash help:** when the game crashes, Stellar explains what went wrong in plain words and offers a fix.
- **Friends, parties and messages** (see [Stellar Social](#stellar-social)).

**In game** (press **Right Shift** for the Stellar menu)

- **HUD:** 35+ modules such as FPS, potion effects, armor, coordinates, keystrokes, CPS, ping, speed and more, each movable in the HUD editor.
- **Zoom (C), Freelook, Fullbright, Block Outline, Hurt Camera and TNT timers.**
- **Time and Weather, Chunk Borders, Stopwatch and Custom Text:** choose the time and weather you see, show chunk edges, and put a stopwatch or your own line of text on the HUD.
- **Stellar Practice:** fight a player-shaped bot in your own practice world, with several kits, bot levels and arenas. Start it from the launcher's Practice button, the menu or `/stellar practice`.
- **Stellar Statistics:** kills, deaths, KDR, combos, accuracy, playtime, distance, FPS and ping, per session and all-time, with an optional summary when you leave.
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
- **Hotbar:** lock slots so you can't drop or move their items by accident, and choose how the scroll wheel works. **Scrollable Tooltips** scroll tooltips taller than the screen.
- **World:** waypoints (`/stellar waypoint`), death waypoints and nether coordinate conversion.
- **Minimap and world map:** a minimap with cave mode (underground and in the Nether it shows the caves at your level), player faces, mobs, waypoints, a chunk grid, zoom keys (= and -) and coordinates, facing, biome and time under it. Waypoint Markers show your waypoints in the world with their distance and a beacon beam in their colour (switch beams off for all waypoints in the module, or for one in its editor). The world map (M) has Overworld, Nether and End tabs, a waypoint list, follow (F), a grid (G), slime chunks (S), and the biome, height and chunk under the cursor. The waypoint editor has the name, exact coordinates (or Here), dimension, a 36-colour palette or any hex colour, 12 icons, and switches for showing the waypoint, its beam and its name marker, with a live preview.
- **Slime chunks:** on the world map (S) and the minimap (setting). In singleplayer Stellar reads the seed itself; for a server, type the seed in on the world map or with `/stellar seed <seed>`.
- **Stellar Boost, Focus, Orbit and Streamer Mode:** a one-click performance optimizer, a distraction-free competitive mode, a radial quick menu (hold Z), and hiding of servers, coordinates and names.
- **Configs:** save, share and apply whole setups, including public configs from creators.

Stellar picks video settings that suit your PC when you ask it to, and works with Sodium for the best FPS. How fast it is and how that was measured: [docs/PERFORMANCE.md](docs/PERFORMANCE.md).

## FAQ

**Is Stellar allowed on servers?**
Stellar has no cheats: no auto-clicker, no reach, no auto-totem. Some servers forbid individual features (for example Hypixel forbids Freelook and players on the minimap). Stellar switches those off by itself on servers it knows, follows the "fair play" signals servers send to minimap mods, and marks features in the menu that some servers don't allow. Each server has its own rules, so check them if you're unsure.

**Windows says "Windows protected your PC".**
The installer isn't code-signed yet, so Windows SmartScreen warns about it. Click **More info**, then **Run anyway**. Only download Stellar from [this repository's Releases page](https://github.com/superlavaman1000/Stellar-client1/releases/latest).

**Do I need to pay?**
No. Stellar is free. Cosmetics are earned with Stardust from playing; nothing sold gives a gameplay advantage.

**Where are my files?**
Profiles, worlds and settings are in `%APPDATA%\Stellar Launcher`. Uninstalling (Windows Settings > Apps) keeps your worlds there; delete that folder to remove everything.

**The game crashed.**
The launcher shows what went wrong and a fix. If that doesn't help, press **Get share link** and [open an issue](https://github.com/superlavaman1000/Stellar-client1/issues) with the link.

## Stellar Social

Friends, parties, direct messages, joining a friend's server, Stellar Sync backups, the Workshop and the cosmetics store use Stellar Social. It is in beta and may be offline at times; everything else in Stellar works without it. You can switch it off in the launcher's Settings. See the [privacy notice](PRIVACY.md) for what it stores.

## Support

Found a bug or have an idea? [Open an issue](https://github.com/superlavaman1000/Stellar-client1/issues).

## Developers

Building, running and releasing Stellar: [docs/DEVELOPING.md](docs/DEVELOPING.md).

---

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
Stellar Client is © 2026 Stellar Client, all rights reserved (see [LICENSE](LICENSE)). Third-party parts: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). [Privacy](PRIVACY.md).
