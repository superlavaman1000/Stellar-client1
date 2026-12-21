> **Internal concept notes.** Early brainstorming from the start of the project. It isn't a roadmap, a promise of features or a price list. For what Stellar does today, see the [README](../README.md).

# 🌠 Stellar Client — Full Concept

**Light Years Ahead.**

Stellar Client combines the customization of Feather, the polished experience of Lunar, and the mod management of Modrinth, with its own identity focused on modern Minecraft PvP, performance and content creation.

---

## 1. Branding & Design

### Color scheme

| Color | Hex | Purpose |
|---|---|---|
| 🟣 Cosmic Purple | `#8B5CF6` | Primary |
| 🔵 Electric Blue | `#38BDF8` | Secondary |
| 🩵 Stellar Cyan | `#22D3EE` | Highlights |
| ⚫ Midnight Black | `#09090F` | Background |
| 🟪 Deep Space | `#161624` | Panels |
| ⚪ Pure White | `#FFFFFF` | Text |

### Design features

- Blocky, gradient Stellar S logo
- Animated starfield backgrounds
- Shooting stars
- Smooth menu transitions
- Rounded corners
- Transparent glass panels
- Custom Minecraft loading screen
- Custom startup sound
- Animated buttons
- Custom mouse cursor
- Adjustable background blur
- Multiple selectable themes

### Themes

| Theme | Colors |
|---|---|
| Nebula | Purple and cyan |
| Supernova | Red and orange |
| Eclipse | Black and white |
| Aurora | Green and blue |
| Solar | Gold and yellow |
| Andromeda | Pink and purple |
| Glacier | Ice blue and white |
| Void | Pure black and dark purple |

## 2. Stellar Launcher

Foundation already built: profiles, Modrinth integration, automatic Java installation and Minecraft downloads.

### Navigation

| Tab | Features |
|---|---|
| Home | Play button, news, updates |
| Library | Versions, instances and profiles |
| Discover | Mods, modpacks, shaders and resource packs |
| Servers | Favorite and featured servers |
| Friends | Friends, parties and messages |
| Wardrobe | Cosmetics and skins |
| Studio | Screenshots, recordings and replays |
| Statistics | Playtime and PvP statistics |
| Settings | Performance and launcher configuration |

### Launcher features

- ✅ Microsoft account authentication (switches on once the Azure app ID is in launcher/src/main/auth-config.js)
- ✅ Multiple account switching
- ✅ Automatic updates
- ✅ Automatic Java installation
- ✅ Minecraft version management
- ✅ Custom RAM allocation
- ✅ Automatic RAM recommendations
- ✅ Custom JVM arguments
- ✅ Fabric support
- Forge and NeoForge support eventually
- Drag-and-drop mod installation
- ✅ Automatic dependency installation
- ✅ Incompatible mod detection
- ✅ Duplicate mod detection
- ✅ Mod update notifications
- Automatic world backups
- ✅ Repair installation button
- Download speed limits
- Discord Rich Presence
- ✅ Launch directly into a server
- Custom launcher backgrounds
- ✅ Minimize to system tray
- ✅ Automatic crash analysis
- Stable, beta and experimental release channels

### Minecraft version priorities

1. 26.3
2. 1.21.11
3. 1.21.8
4. 1.21.4
5. 1.20.1
6. 1.16.5
7. 1.8.9

Modern PvP versions come before legacy versions.

**How players get other versions today (Dec 2026):** Stellar Client itself is built for one Minecraft version (26.3). It joins servers on every release from **1.21 to 26.3** through [ViaFabricPlus](https://modrinth.com/mod/viafabricplus) (GPL-3.0, by the ViaVersion team), a separate mod the launcher downloads from Modrinth into every instance that starts with Stellar: the build for that instance's Minecraft version, kept up to date, never bundled with Stellar and never doubled when the player already has one (`launcher/src/main/viafabricplus.js`). In game, Stellar talks to it only through its public API, by reflection (`connection/ServerVersions.java`), so Stellar runs the same without it. The version picker: Auto (the default) finds each server's version from the server-list ping; each server can be set to one version under Edit on the server list (saved with the server in servers.dat), and the default for servers on Auto and Direct Connect is Server Version in the Stellar menu or the Version button on the multiplayer screen. ViaFabricPlus's own buttons are hidden in favour of Stellar's. Every Stellar feature keeps working; features a server's version doesn't have (maces before 1.21, spears before 1.21.11) simply don't come up. Servers newer than Stellar's own version (26.4) need a Stellar build for that version: ViaFabricPlus only translates to older servers. Native Stellar builds for older versions (a real port per version, e.g. 1.21.11 or 1.8.9) remain the long-term plan in the order above.

## 3. In-Game Mod Menu

Default keybind: **Right Shift**. Opens a dark transparent interface with a searchable grid of modules.

### Categories

Favorites · Performance · PvP · HUD · Visuals · Movement · Inventory · Chat · World · Multiplayer · Cosmetics · Accessibility · Recording · Profiles · Settings

### Customization

Every applicable module should have:

- ✅ Enable/disable toggle
- ✅ Individual keybind
- ✅ Custom colors
- Gradient support
- ✅ Opacity
- ✅ Scale
- Font selection
- ✅ Background settings
- Outline settings
- Rounded corners
- Animation speed
- ✅ Reset to default
- ✅ Favorite button

## 4. HUD Modules

| Module | Function |
|---|---|
| ✅ FPS | Current FPS |
| ✅ CPS | Left and right clicks |
| ✅ Keystrokes | Keyboard and mouse inputs |
| ✅ Coordinates | XYZ position |
| ✅ Armor Status | Armor durability |
| ✅ Potion Effects | Active effects and timers |
| ✅ Ping | Server latency |
| ✅ Direction HUD | Compass |
| ✅ Speedometer | Blocks per second |
| ✅ Combo Counter | Consecutive hits |
| ✅ Hit Distance | Estimated distance of landed hits |
| ✅ Session Timer | Current session length |
| ✅ Clock | Real-world time |
| ✅ Biome Display | Current biome |
| ✅ Memory Usage | RAM consumption |
| ✅ CPU Usage | Processor usage |
| GPU Usage | Graphics card usage |
| ✅ Frame Time | Frame performance graph |
| ✅ Server TPS | Estimated server performance where available |
| ✅ Inventory HUD | Inventory preview |
| ✅ Item Counter | Selected item quantities |
| ✅ Arrow Counter | Remaining arrows |
| ✅ Totem Counter | Remaining totems |
| ✅ Pearl Counter | Remaining pearls |
| ✅ Durability Warning | Low durability alerts |
| ✅ Low Health Warning | Configurable health alerts |
| ✅ Held Item | Current item information |
| ✅ Player Count | Online players |
| ✅ Server Display | Current server |
| ✅ Music Display | Currently playing music |
| ✅ Day Counter | Minecraft world day |
| ✅ Potion Inventory | Remaining potions |
| ✅ Elytra Durability | Flight durability |
| ✅ XP Display | Experience information |
| ✅ Resource Pack Display | Active packs |
| ✅ Input Display | Mouse movement visualization |

### HUD Editor

- ✅ Drag and drop elements
- ✅ Snap-to-grid
- ✅ Alignment guides
- ✅ Resize handles
- ✅ Multi-select
- ✅ Undo and redo
- ✅ Lock positions
- ✅ Individual element previews
- ✅ Import and export layouts
- ✅ Separate layouts for different resolutions

## 5. PvP Features

One of Stellar's biggest selling points.

### Combat visuals

- ✅ Custom crosshair
- ✅ Dynamic crosshair
- ✅ Crosshair editor
- ✅ Adjustable hit color
- ✅ Adjustable damage tint
- ✅ Custom hit particles
- ✅ Custom critical particles
- ✅ Custom hit sounds
- ✅ Kill sounds
- ✅ Kill effects
- ✅ Combo counter
- ✅ Damage indicators where supported
- Shield durability display
- ✅ Armor durability warnings
- ✅ Attack cooldown display
- ✅ Shield cooldown display
- ✅ Ender pearl cooldown
- ✅ Wind charge cooldown
- ✅ Totem pop counter
- ✅ Potion expiration alerts
- ✅ Custom death screen
- ✅ Kill streak counter
- ✅ Fight duration timer
- Adjustable damage tilt
- Player hit sway animations

### Item animations

- Custom sword swinging
- ✅ Custom hand positioning
- ✅ Adjustable item size
- ✅ Adjustable item rotation
- ✅ Adjustable swing speed visually
- Old-style animations
- Smooth item switching
- Custom eating animations
- Custom bow animations
- ✅ Shield positioning
- ✅ Smaller shield
- Custom totem animation
- ✅ Adjustable totem pop size
- Custom enchantment glint
- ✅ Adjustable fire overlay
- ✅ Adjustable pumpkin overlay

### PvP presets

Sword PvP · Axe PvP · Crystal PvP · Diamond SMP · Netherite SMP · Mace PvP · Spear PvP · UHC · Pot PvP · Netherite Pot · Vanilla · Bedwars · Skywars · Practice

Each preset automatically organizes relevant HUD elements, visual settings and performance options.

Multiplayer features stay compliant with individual server rules, with no combat automation.

## 6. Stellar Performance Engine

The launcher already installs Sodium and Lithium for compatible versions.

### Additional optimization integrations

Investigate compatibility and licensing for: FerriteCore, ImmediatelyFast, Entity Culling, More Culling, Dynamic FPS, ModernFix, Enhanced Block Entities, BadOptimizations, Noisium, Krypton. Availability depends on the Minecraft version.

### Built-in optimization settings

- ✅ Dynamic render distance
- ✅ Background FPS limiter
- ✅ Particle limits
- ✅ Entity render distance
- ✅ Reduced menu GPU usage
- Animation controls
- Chunk loading controls
- ✅ Memory monitoring
- ✅ Stutter detection
- ✅ Automatic graphics recommendations
- Shader management
- ✅ Performance benchmarking

### Performance presets

| Preset | Purpose |
|---|---|
| Potato | Very low-end computers |
| Performance | Maximum FPS |
| Competitive | Low latency and consistent frame times |
| Balanced | Quality and performance |
| Quality | Improved graphics |
| Ultra | High-end computers |
| Cinematic | Recording and screenshots |

### Stellar Boost

A one-click optimization feature that detects hardware, recommends settings and runs a benchmark. It displays average FPS, 1% low FPS, frame-time consistency, RAM usage, GPU utilization and before-and-after results.

## 7. Visual Features

- ✅ Smooth zoom
- ✅ Scrollable zoom
- Motion blur
- Adjustable saturation
- Color correction
- Custom skyboxes
- Shader support
- Custom fog
- Custom clouds
- Smooth camera
- ✅ Camera roll
- ✅ Custom FOV
- ✅ Dynamic FOV controls
- Adjustable hurt camera
- Custom menu panoramas
- Weather visuals
- Custom loading screens
- Custom fonts
- Custom nametags
- Chat background customization
- Animated inventory
- Smooth scrolling
- Smooth hotbar
- Custom experience bar
- Custom health bars
- Custom hunger bars
- Custom hearts
- Custom boss bars
- 3D skin layers
- Resource pack previews

## 8. Quality-of-Life Mods

### Movement and controls

- ✅ Toggle sprint
- ✅ Toggle sneak
- Auto walk where permitted
- Raw mouse input options
- Individual sensitivity profiles
- ✅ Zoom sensitivity
- ✅ Keybind search
- ✅ Keybind conflict detection
- Double-tap prevention
- Controller support

### Inventory

- ✅ Shulker box previews
- Storage previews
- ✅ Item durability percentages
- ✅ Enchantment descriptions
- ✅ Potion descriptions
- Advanced tooltips
- Favorite item protection
- ✅ Item drop confirmation
- ✅ Inventory search
- Recipe lookup
- ✅ Item information
- Better creative inventory

### World

- ✅ Waypoints
- ✅ Death waypoints
- ✅ Direction markers
- ✅ Nether coordinate conversion
- ✅ Biome information
- World bookmarks
- ✅ Light level display
- Chunk border toggle
- ✅ Screenshot location saving
- World backup manager

Some of these should automatically disable on servers that prohibit them.

## 9. Chat System

- ✅ Chat timestamps
- ✅ Chat tabs
- ✅ Message history
- ✅ Chat search
- ✅ Copy messages
- ✅ Clickable coordinates
- ✅ Mention notifications
- ✅ Custom notification sounds
- ✅ Duplicate message stacking
- ✅ Spam filtering
- ✅ Custom chat colors
- Adjustable chat opacity
- Chat resizing
- ✅ Emoji support
- ✅ Friend highlights
- ✅ Private message notifications
- Chat translation
- Screenshot individual messages
- ✅ Customizable chat animations

### Streamer Mode

- ✅ Hide server IP
- ✅ Hide coordinates
- ✅ Hide private messages
- ✅ Hide sensitive chat messages
- ✅ Hide account information
- ✅ Hide friend notifications
- ✅ Replace player names locally
- Hide authentication information

## 10. Stellar Social

A built-in social system for Stellar users.

### Friends

- ✅ Add friends
- ✅ Friend requests
- ✅ Online status
- ✅ Invisible mode
- ✅ Do Not Disturb
- Friend groups
- ✅ Favorite friends
- ✅ Direct messages
- ✅ Server invitations
- ✅ Join friends with permission
- ✅ Recent players
- ✅ Block and report system

### Parties

- ✅ Create parties
- ✅ Party chat
- ✅ Party leader
- ✅ Party invitations
- ✅ Shared server joining
- ✅ Party waypoints
- Private voice channels
- Party member indicators where permitted

### Voice chat

- Proximity voice chat on supported servers
- Push to talk
- Voice activation
- Noise suppression
- Individual player volume
- Mute and deafen
- Microphone testing
- Private group calls
- Speaking indicators

These features require additional infrastructure and privacy protections.

## 11. Stellar Cosmetics

Cosmetics are visible to other Stellar users.

### Categories

Capes · Animated capes · Wings · Halos · Crowns · Hats · Glasses · Masks · Headbands · Horns · Backpacks · Shoulder pets · Orbiting stars · Trails · Emotes · Kill effects · Nametag badges · Custom chat icons · Shields · Elytra designs · Auras · Floating companions

### Signature cosmetics

| Name | Design |
|---|---|
| Event Horizon | Rotating black hole behind the player |
| Nebula Wings | Purple and blue galaxy wings |
| Solar Crown | Animated golden crown |
| Eclipse Halo | Black halo with glowing edges |
| Comet Trail | Shooting star movement particles |
| Astral Cape | Animated galaxy cape |
| Orbit | Small planets rotating around the player |
| Supernova | Expanding star kill effect |
| Void Dragon | Floating cosmic dragon companion |
| Founder's Crown | Exclusive early development cosmetic |
| Starfall | Falling stars around the player |
| Lunar Eclipse | Dark crescent moon accessory |

### Rarity

| Rarity | Color |
|---|---|
| Common | Gray |
| Uncommon | Green |
| Rare | Blue |
| Epic | Purple |
| Legendary | Gold |
| Celestial | Cyan |
| Exclusive | Animated gradient |

## 12. Stellar Studio

A dedicated content creation system.

### Recording

- Gameplay recording
- Instant replay
- Save previous 15 seconds / 30 seconds / 60 seconds / 5 minutes
- Hardware encoding
- Adjustable bitrate
- Microphone recording
- Separate audio tracks
- Automatic kill clips
- Automatic death clips
- Automatic montage markers

### Replay editor

- Free camera during replay
- Keyframes
- Cinematic camera paths
- Slow motion
- Speed ramps
- Field-of-view transitions
- Camera smoothing
- Timeline editor
- Replay exporting
- Hide HUD
- Follow player
- Camera presets

### Screenshot manager

- ✅ Screenshot gallery
- ✅ Screenshot editor
- ✅ Cropping
- ✅ Drawing
- ✅ Blur tool
- ✅ Copy to clipboard
- High-resolution screenshots
- ✅ Optional Stellar watermark

## 13. Stellar Statistics

> ✅ Local statistics, the statistics screen (session and all-time, 7-day playtime, most played servers) and the session summary are in. Cloud sync comes with 1.5.

Track personal statistics across supported servers and practice worlds. Statistics identify which values are estimated or unavailable.

### PvP statistics

Kills · Deaths · KDR · Highest kill streak · Average CPS · Highest CPS · Longest combo · Hits landed · Estimated hit accuracy · Damage dealt where available · Damage received · Totems popped · Pearls thrown · Critical hits · Bow accuracy · Mace eliminations · Shield breaks · Fight duration

### General statistics

Total playtime · Daily playtime · Weekly playtime · Most played server · Most played version · Average FPS · Average ping · Distance traveled · Blocks mined · Items crafted

### Session summary

Shown when a player disconnects:

| Statistic | Example |
|---|---|
| Playtime | 2h 34m |
| Kills | 27 |
| Deaths | 6 |
| KDR | 4.50 |
| Longest combo | 12 |
| Average FPS | 438 |
| Average ping | 32 ms |

## 14. Stellar Practice

> ✅ Stellar Practice is Stellar Orbit, the Combat Hub map with Turtle Dojo and the Orbit features built in (no add-on mods): 32 editable kits in a kit gallery, switchable restocking supply chests, a configurable sparring bot (FixzyTheBot, wearing your own skin, with health hearts over its head), Netherite, Mushroom, Sand and Forest arenas that restore after every fight (chests keep their contents, and the three biome arenas dig down to deepslate), the Orbit Concourse (a floating plaza of buttons for every arena, map, drill, course and tool, reached from the Hall's PLAY wall or /concourse), four parkour courses (Starfall, Outer Space, Rooftops, Ancient City) plus the original Starfall Classic, three ice-boat races (Nova Circuit, Sakura Circuit, Summit Descent) with checkpoints and best times, builder mode, and /exportmap. The Concourse and the courses are built on empty ground the first time you visit them. Stellar ships the map and unpacks it on first use into "Stellar Orbit Hub" (never over another save); the launcher's Practice button opens it. If the Orbit add-on jars are installed, they run the map instead.

A single-player practice environment accessible directly from the launcher. Could integrate the earlier PvP practice world idea and eventually the full collection of 26 PvP kits.

### Practice modes

Sword · Axe · Mace · Spear · Crystal · Diamond SMP · Netherite SMP · Pot · UHC · Bow · Crossbow · Shield · Wind charge · Pearl clutch · Water clutch · Totem practice · Inventory management · Aim training · Movement training · Combo training · Custom kits

### Practice bot settings

Custom armor · Custom enchantments · Adjustable difficulty · Stationary mode · Fighting mode · Knockback settings · Infinite totems · Shield usage · Custom inventory · Movement patterns · Adjustable reaction time

### Arenas

Flat platform · Mushroom island · Desert · Forest · Mountains · Ocean · Nether · End · Custom arenas · Automatic arena resetting

## 15. Unique Stellar Features

### 🌌 Stellar Profiles

Automatically switch entire client configurations when joining different servers. For example:

- ✅ Joining Prism SMP activates your SMP HUD.
- ✅ Joining a practice server activates your competitive HUD.
- ✅ Joining single-player activates your survival settings.
- Starting a recording activates streamer mode.

### ⚡ Stellar Boost

Automatically recommends performance settings based on hardware and measured frame times.

### 🎯 Stellar Focus

A competitive mode that temporarily removes distractions: minimal HUD, friend notifications muted, reduced cosmetic effects, reduced unnecessary particles, performance preset enabled, streamlined chat.

### 🪐 Stellar Orbit

A radial menu accessed by holding a customizable key: change profiles, toggle cosmetics, open friends, save clips, create waypoints, open settings, toggle HUD, change performance presets.

### 🧠 Stellar Diagnostics

An automatic troubleshooting system. When Minecraft crashes, Stellar explains the likely cause in plain English: missing dependencies, incompatible mods, incorrect Java version, memory issues, shader problems, duplicate mods, broken configuration files, Microsoft authentication errors. Includes a Recommended Fix button that makes a backup before changing anything.

### ☁️ Stellar Sync

> ✅ Backs up module settings, HUD layout, profiles, waypoints, wardrobe and statistics to your Stellar Social account, automatically or on demand, and restores them anywhere.

Optional cloud synchronization for settings, profiles, HUD layouts, keybinds, cosmetics, favorite servers, resource pack lists and waypoints.

### 🎨 Stellar Workshop

> ✅ First version: share and install HUD layouts, crosshairs, themes and whole configs, with likes, downloads, search and sorting. Installed items can only change the settings of their own kind.

A community marketplace for free, shareable configurations: HUD presets, crosshairs, themes, modpacks, PvP configurations, sound packs, resource packs, replay presets and creator profiles.

### 📊 Stellar Insights

> ✅ First version: fight reports with a hit timeline, accuracy, misses, crit rate, lost combos, damage, hotbar switching, comparison to your usual and tips, plus a top-down replay of both fighters' movement (`/stellar insights`).

Post-fight analytics for practice sessions: when a combo was lost, missed attacks, movement patterns, critical hit percentage, hotbar switching speed, potion management and improvement over previous sessions.

## 16. Ranks & Badges

| Rank | Color |
|---|---|
| Owner | Dark red |
| Co-Owner | Red |
| Administrator | Light red |
| Developer | Cyan |
| Manager | Orange |
| Moderator | Blue |
| Helper | Green |
| Designer | Pink |
| Partner | Gold |
| Creator | Light purple |
| Tester | Yellow |
| OG | Aqua |
| Stellar+ | Cosmic purple gradient |
| Member | White |

### Special badges

Founder · Alpha Tester · Beta Tester · Verified Creator · Bug Hunter · Contributor · First 100 Players · First 1,000 Players · Tournament Winner · Community Veteran

## 17. Stellar+ Membership

Every competitive and performance feature stays completely free.

### Free

- All PvP modules
- All performance optimizations
- All HUD customization
- All Minecraft versions supported by Stellar
- Unlimited local profiles
- Mod installation
- Friends
- Basic cosmetics
- Practice mode
- Recording

### Stellar+ (suggested $4.99/month)

- Exclusive monthly cosmetics
- Animated profile backgrounds
- Custom gradient nametags
- Exclusive launcher themes
- Stellar+ badge
- Additional cloud storage
- Cosmetic customization
- Early-access cosmetic previews
- Exclusive emotes
- Custom launcher music

### Individual cosmetic prices (proposed)

| Cosmetic | Suggested price |
|---|---|
| Hats | $1.99 |
| Capes | $3.99 |
| Animated capes | $5.99 |
| Wings | $6.99 |
| Pets | $4.99 |
| Emotes | $1.99 |
| Cosmetic bundles | $9.99 |

Minecraft's commercial usage rules must be reviewed before launching a store.

## 18. Stellar Discord

- **Information:** welcome, rules, announcements, development-updates, sneak-peeks, changelogs, downloads, roadmap, faq
- **Community:** general, screenshots, clips, memes, suggestions, polls, looking-for-group, showcase
- **Support:** create-ticket, bug-reports, known-issues, installation-help, account-support
- **Development:** alpha-testing, beta-testing, developer-chat, design-chat, feature-planning

## 19. Website

**Pages:** Home, Download, Features, Cosmetics, Store, Community, Partners, Changelog, Documentation, Support, Account dashboard, Server status, Privacy policy, Terms of service

**Homepage:**

> **STELLAR CLIENT**
> Light Years Ahead.
>
> Built for competitive Minecraft. Customize your experience, improve your performance, and play your way.

## 20. Development Roadmap

| Version | Focus |
|---|---|
| ✅ 0.1 Alpha | Launcher, basic HUD, Fabric and performance mods |
| ✅ 0.2 Alpha | Right Shift menu and HUD editor |
| ✅ 0.3 Alpha | PvP modules and custom crosshairs |
| ✅ 0.4 Alpha | Animations, visuals and themes |
| ✅ 0.5 Alpha | Microsoft authentication and account management |
| ✅ 0.6 Alpha | Profiles, mod management and crash diagnostics |
| ✅ 0.7 Beta | Cosmetics and wardrobe |
| ✅ 0.8 Beta | Friends, parties and social features |
| ✅ 0.9 Beta | Performance testing, installer and automatic updates |
| 1.0 Release | Official public launch |
| 1.1 | Additional Minecraft versions |
| 1.2 | Stellar Studio (screenshot manager ✅, recording and replay to do) |
| ✅ 1.3 | Stellar Practice |
| ✅ 1.4 | Stellar Workshop |
| ✅ 1.5 | Cloud synchronization and advanced statistics |
