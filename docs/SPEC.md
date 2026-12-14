# Stellar Client — master build prompt

Act as lead designer and engineer for Stellar Client, an independent, PvP-first Minecraft Java Edition launcher and in-game client. Inspect the repository, preserve working code, identify constraints and start implementing the first playable milestone. Use this document as the product specification across sessions. Deliver runnable increments with evidence.

## 1. Product direction

A returning player should be able to launch a favorite PvP setup in one click, move a HUD widget between matches and review a practice session afterward. Switching to a building profile must preserve the competitive setup.

Use Feather Client (https://feathermc.com/) as a reference for convenient mod management, HUD editing and cross-server friendships. Create original Stellar artwork, code, navigation, sounds and branding. Never extract another client's assets or package Minecraft files in the installer.

Assume Windows 10/11 x64 first, modern shield-and-totem PvP, Minecraft Java 1.21.1, Fabric and Java 21 as the initial target. Verify the exact combination with upstream documentation and a clean launch before locking versions. Reserve legacy 1.8.9 for a separate future adapter and profile. Only advertise tested versions.

## 2. Art direction — a night sky over a duel arena

- Draw a white four-point star with a long lower point and a thin lavender orbit passing behind the upper left and in front of the lower right. Simplify to a star at 16 px. Set STELLAR uppercase, weight 750, tracking 0.12em. Use “Stellar Client” in window titles.
- Use deep ink #090C14 for the window, #101522 navigation, #161D2D panels, #202A40 raised controls and #2B354B dividers. Primary text #F4F7FF, secondary #ACB8D1, lavender #B6A4FF, cyan #6BE4F5, success #66E1AC, warning #FFD081, error #FF8495. Primary buttons have dark #0B0D18 text on lavender. Reserve cyan for focus, selection handles and chart details. Pair states with labels or icons.
- Bundle licensed Space Grotesk for headings and Inter for controls with system fallbacks. Hero 36/42 bold, page title 26/32 semibold, section 18/24, body 14/20, label 12/16 medium. Tabular digits for counters. Include a readable bitmap font option in game.
- Use a 4 px base grid, 8 px icon gaps, 12 px control gaps, 16 px panel padding, 24 px section gaps and 32 px page margins. Controls 40 px high with 8 px corners, panels 14 px, hero 18 px. Use 1 px borders, 20 px outline icons and 2 px cyan focus rings. Avoid constant glow, nested tiles and particles behind text.
- Hover brightens in 120 ms. Press moves down 1 px for 80 ms. Drawers slide 12 px and fade in 180 ms. Respect reduced motion. Keep artwork static by default. Turn off expensive blur and decorative motion in low-end mode.

## 3. Desktop launcher

Design at 1280 × 800 logical pixels, minimum 960 × 640. Use native window controls and a 40 px title bar. Below it place a 208 px left rail and scrollable main area. Below 1120 px collapse the rail to 68 px with tooltips and accessible names. Below 1040 stack secondary columns. Support 150–200% display scaling without clipping launch controls.

**Rail** — Star and wordmark at top. Group Home, Instances, Mods, Servers, then Friends, Wardrobe and Gallery. Pin Settings and a square player-head account switcher at the bottom. Active row uses lavender tint, a 3 px left marker and bright text. Hide unfinished routes outside development builds.

**Home** — At 1280 px start content at x=240. Put “Home” left, downloads and friend status right. At y=128 place a 1008 × 304 hero with original voxel artwork of a basalt duel arena floating above clouds, two distant blocky players on the right and a pale eclipsed moon above the far tower. Horizon at 62% height. Fade the left 55% into opaque ink for readability. Create a local SVG silhouette fallback.

Inset content 32 px. Show a small star beside “ACTIVE INSTANCE”, a profile name such as “Crystal PvP”, then a line like “1.21.1 · Fabric · 12 mods” computed from the manifest. Bottom left holds a 212 × 52 lavender “Launch” button with play icon, a separate 52 px profile selector and quiet “Edit instance” action. Selector lists name, version, last played and “New instance”. Use “Sign in with Microsoft” when signed out and “Create your first instance” when signed in without a profile. Keep the action in the same location.

At y=456 use two columns, 624 and 360 px with a 24 px gap. Left shows up to three recent servers with icon, name, latency and Join. Right shows last practice duration, best combo and a labeled CPS timeline. Provide “Add a server” and “Start a practice session” empty states. Never fabricate activity, friends, counts, performance or availability. Place release notes below these tasks.

**Launch flow** — System browser sign-in → verify Java Edition ownership → select isolated instance → resolve dependencies → verify files → start game → Running. Display stage, measured bytes, cancel where safe and live logs. Prevent duplicate launches. On failure retain the instance and offer Retry, View log and Copy redacted report. Restore launcher on exit with the session summary if available.

**Instances and Mods** — Offer PvP, Builder, Survival and Low-end presets. Support clone, rename, backup, restore and confirmed deletion. Show active instance above every mod list. Separate built-in modules from external JARs. Provide search, categories, enabled-only filter, version, source, dependencies, compatibility, toggle and settings. Support local JAR import with trust warning and a compatible catalog where permitted. Preview dependency changes. Detect duplicate IDs and conflicts. Mark restart requirements. Maintain a last-known-good manifest and safe launch.

**Servers** — Favorites above recents. Display address on demand, version compatibility, latency and last profile. Confirm profile changes before Join. Failed ping shows “Unavailable”.

**Settings** — Group account, Java runtime, memory, downloads, directories, appearance, keybinds, privacy, accessibility, diagnostics and updates. Show disk usage before install. Include stable and opt-in preview channels with release notes and rollback.

## 4. In-game interface

- Title screen uses the arena panorama, centered star and wordmark, then a 260 px wide stack for Multiplayer, Singleplayer, Practice, Stellar Settings and Quit. Preserve vanilla options, accessibility, language, Realms and other mod entry points. Include a vanilla menu toggle.
- Right Shift opens the remappable overlay. Escape backs out one level. At 1920 × 1080 use a centered 1080 × 680 panel constrained to 92% of logical viewport dimensions. Dim the world 45%. Disable combat blur by default. Multiplayer continues running. Release held gameplay inputs while editing and restore focus cleanly.
- Top row contains search, profile, Undo and HUD Editor. Use a 184 px category rail and responsive three-, two- or one-column grid. Cards have icon, name, one-line description, switch, favorite star and gear. Card opens settings. Only the switch toggles the module. Use a 340 px inspector or full-width detail page on small screens. Include reset, preview and keybind conflict warnings.
- HUD Editor shows live or clearly labeled sample data, drag handles, resize corners, cyan outlines, alignment guides and optional 8 px snap grid. Alt bypasses snapping. Arrows move 1 px, Shift+arrow 10 px. Support multi-select, anchors, scale, lock, hide, undo/redo, Save and Cancel. Keep widgets in bounds after resolution, GUI scale or aspect changes. Avoid chat, scoreboard, boss bars, subtitles and hotbar.
- Default PvP layout at 1920 × 1080 scales with GUI settings. Use 16 px safe margins. Put FPS and ping on one line top left with a 112 px wide WASD, mouse and CPS cluster 10 px below. Effects top right, armor immediately right of the hotbar and cooldowns left. Leave the center clear except for the crosshair. Hide empty widgets. Inventory, combo and session widgets start off. Keep branding out of gameplay.

## 5. Feature contract

Every module needs a stable ID, category, description, defaults, availability reason, settings schema, reset and lifecycle cleanup. Distinguish local observations, estimates and confirmed events. Explain unavailable controls. Respect server rules and offer a conservative multiplayer preset. Never promise universal server approval. Exclude combat automation, automated building, hidden entity tracking, reach changes and anti-cheat bypasses.

### PvP — highest priority

- Keystrokes show movement, jump, sprint, sneak and mouse buttons using actual bindings. Count left and right CPS separately over a rolling second, once per press transition. Display FPS, optional frame-time graph and ping with unavailable state.
- Armor HUD includes icons, remaining durability or percentage and low thresholds. Potion effects include amplifier, timer, sorting and expiry warnings. Inventory HUD mirrors the player's own slots with adjustable rows and scale.
- Crosshair editor offers dot, plus, ring and transparent PNG with thickness, gap, size, opacity, outline, color and perspective visibility. Preview on bright and dark backgrounds.
- Hit colors, particle style, density and lifetime affect visuals only. Hurt camera supports damage tilt strength, direction where available, duration and reduced motion.
- Shield disable and ender pearl cooldowns use local state and label estimates. Count observed totem pops separately for self and visible opponents. Reset per session. Never infer hidden inventory.
- Combo counter counts consecutive confirmed hits on one target. Reset on receiving damage, target change, death or configurable idle timeout, default 3 seconds. Label estimates or disable when attribution is unreliable. Never count swings as hits.
- Dropped-item physics, hand offsets, scale, swing appearance and per-item viewmodel presets affect rendering only. Include vanilla reset.
- Practice sessions support start/stop, elapsed time, CPS history, best combo, observed hits, deaths, totems and previous-session comparison. Show accuracy only with reliable data. Store history locally with export and deletion.
- Replay recording is opt-in. Evaluate a compatible provider. Include recording indicator, stop, disk quota, timeline, bookmarks, playback speed and interrupted recording recovery. Explain chat and player data capture. Restrict replay inspection to playback outside live competitive play.

### Builder

- Integrate Litematica and required dependencies where compatible. Include schematic selection, anchored block placement previews, layer controls, material lists, missing counts and progress tracking. Use supported interfaces or open provider controls. Never simulate unavailable data.
- Add two-point measurements with axis distances and volume, chunk borders, light level overlays, targeted block and entity information, named coordinate markers and dimension-aware distances. Suggest block palettes using selected block colors and texture swatches.
- Add customizable hold/toggle zoom with smooth sensitivity and timelapse recording with interval, output folder, storage estimate and stop control.

### Survival and casual

- Explored-terrain minimap, private waypoints, dimension filters and death markers with expiry. Respect server restrictions. Leave radar and cave mapping off.
- Shulker box previews for known contents, AppleSkin-style hunger and saturation information, adjustable dynamic lighting, resource pack manager with ordering and conflict feedback, shader support with recovery switch.
- Screenshot gallery with thumbnails, full-screen viewing, favorites, open folder and confirmed delete. Add ambient sound categories, local visual weather/time customization, in-game music controls and visual or audible fishing notifications without automatic fishing.

### Performance

- Evaluate Sodium, Lithium, Entity Culling, Dynamic FPS and Iris against the pinned version matrix. Record source, license, dependencies, tested versions and incompatibilities. Avoid duplicate optimizations. Respect redistribution permissions.
- Offer Auto, Competitive, Balanced, Quality and Low-end presets. Preview changes. Include render distance, entity distance, particle caps, background FPS, shader controls and memory guidance. Preserve manual overrides. Low-end disables expensive effects and reduces nonessential particles while keeping critical cues.
- Benchmark a repeatable local scene for 60 seconds after warm-up. Record hardware, version, mods, resolution, settings, average FPS, 1% low, p95 frame time and peak heap. Define 1% low as 1000 divided by mean of the slowest 1% of frame times in ms. Compare equivalent runs and export CSV. Report measured results only.

### Personalization

- Widgets support custom fonts, size, foreground, background, padding, opacity, shadow, corners and optional gradients or RGB cycling. Global themes support local menu backgrounds, transparency, blur and custom animation speed. Include high contrast and reduced motion.
- Versioned configs resolve defaults → global → instance → server override. Show each setting's source and allow individual override removal. Export without secrets, personal paths, messages or private addresses. Validate imports, preview differences, back up and support rollback. Reject executable content.
- Wardrobe shows rotatable player preview, cape, wings and accessory slots, hide-all and first-person visibility. Use original or licensed assets. Explain who can see cosmetics. No gameplay advantages.

### Social

- Friends list includes requests, search, favorites, online/away/busy/invisible states and player profiles. Add private messages, parties, leader transfer, leave, invites and Join Friend only for explicitly shared destinations. Never auto-connect from incoming messages.
- Include mute, block, report, request permissions, rate limits and notification controls. Discord Rich Presence is opt-in with server details hidden by default. Respect account communication restrictions. Keep gameplay usable during social outages.
- Cosmetic gifting requires verified ownership, recipient preview, confirmation, duplicate protection, server-side entitlements and receipts. Start with free test items. Exclude payments until separately authorized.

## 6. Engineering requirements

Prefer Tauri 2, Rust, React and TypeScript for desktop, Fabric with Java and Gradle for the game, and a separate social service. Adapt to existing working code. Share versioned schemas and design tokens. Keep desktop UI out of the game render loop. Use a private local channel for launch status and session summaries.

Use supported Microsoft sign-in and Minecraft entitlement flows with authorized app registration. Store refresh credentials in the OS credential vault. Never collect passwords or bypass ownership. If registration is unavailable, document the dependency, confine fixtures to development and test the mod through a legitimate development environment. Verify manifests, downloads and update signatures. Stage updates atomically and recover interrupted installs. Leave existing .minecraft directories untouched by default.

Keep disk, network and expensive calculations off the render thread. Bound history buffers, cache text measurements, release resources on disconnect and test repeated world changes. Make analytics and crash uploads opt-in. Redact local logs. Verify upstream documentation, branding guidelines and licenses before distribution. Include third-party notices and an independent-project disclaimer.

## 7. Build order and proof

1. **First playable slice.** Build Home, sign-in, one isolated Fabric instance, launch progress, logs and recovery. Launch a world with working FPS, ping, CPS, keystrokes, armor and effects. Implement Right Shift, search, toggles, HUD move/resize, Save, Cancel and persistence. Restart to verify. Prioritize this complete path over empty screens.
2. **Competitive release.** Add remaining PvP tools, practice history, profile switching, mod management, performance presets and benchmarking. Validate hit attribution and replay compatibility separately.
3. **Builder and survival.** Add optional integrations, gallery, packs, shaders, full personalization and configuration sharing. Test with and without each provider.
4. **Connected release.** Add social services, wardrobe, gifting and Discord integration. Test two accounts, blocked users, reconnects and revoked sharing.
5. **Release candidate.** Test clean install, upgrade, rollback, uninstall with data retention, network loss, low disk space, invalid Java, corrupt configs and incompatible mods. Package a Windows build when prerequisites are available.

Run automated tests for changed logic and manually verify real user flows where possible. Cover CPS window boundaries, profile precedence, HUD bounds, canceled installs and secret redaction. Capture actual launcher screenshots at 1280 × 800 and 960 × 640, and in-game screenshots at 1366 × 768 and 1920 × 1080. Check keyboard navigation, scaling, contrast and long player names. Maintain a feature checklist with implemented, tested, blocked and planned states.

At each handoff provide changed files, exact run commands, test results, screenshots where available, unresolved dependencies and the next playable milestone. Clearly label prototypes. Never claim a successful launch, integration or performance improvement without evidence.
