# Feature checklist

States: **Tested** (implemented and verified with evidence) · **Implemented** (works, no end-to-end proof yet) ·
**Prototype** (UI only, no real backend) · **Blocked** · **Planned**.

Evidence: unit tests (`mod`: 30 JUnit, `launcher`: 34 Vitest), in-game dev harness reports and screenshots
in `docs/screenshots/`.

## Milestone 1: first playable slice

| Feature | State | Evidence / note |
| --- | --- | --- |
| Fabric 1.21.1 mod builds and loads | Tested | dev launch logs, screenshots |
| FPS widget | Tested | `game/stellar-capture-hud-1920x1080.png` |
| Ping widget with unavailable/local state | Implemented | singleplayer "local" shown; multiplayer not yet tested on a server |
| Keystrokes from actual bindings, jump/sprint/sneak | Tested | screenshot shows W and LMB pressed |
| Left/right CPS, rolling window, press transitions | Tested | `CpsCounterTest`; harness: 10 injected, 9 inside last second, counter 9 |
| Armor durability, percent option, low thresholds | Tested | screenshot (29 left shows red) |
| Potion effects: amplifier, timer, sort, expiry warning | Tested | `stellar-shots-hud-1366x768.png` |
| Vanilla effect icons hidden while widget is on | Implemented | |
| Right Shift overlay (remappable), Esc backs out one level | Tested | overlay screenshots |
| Search, categories, favorites, toggle, inspector, settings, reset, undo | Tested | `overlay-search-inspector` screenshot |
| Keybind conflict warning | Implemented | |
| 45% world dim, no blur, world keeps running | Implemented | |
| Held inputs released when overlay/editor opens | Implemented | `KeyMapping.releaseAll()` in `added()` |
| HUD editor: drag, resize, grid, guides, Alt bypass, arrows, multi-select, lock, hide, undo/redo | Tested (drag, resize); Implemented (rest) | `editor-edited` screenshot |
| Sample data labelled in editor | Tested | "SAMPLE" tag on effects in editor screenshot |
| Reserved vanilla areas shown, overlap warning | Implemented | approximate zones |
| Save / Cancel | Tested | harness Save path |
| Persistence across restart | Tested | `verify-report`: keystrokes and armor layouts identical after a new game process |
| Corrupt config recovery | Tested | `ConfigStoreTest` |
| HUD bounds after resolution/scale change | Tested | `WidgetLayoutTest` |
| Launcher Home layout, rail collapse, column stacking | Prototype | `launcher/` screenshots at 1280x800 and 960x640 |
| Launch state machine (no duplicate launch, safe cancel, retry keeps instance) | Tested | `launchState.test.ts` |
| Log redaction and copyable report | Tested | `redact.test.ts`, `home-failed.png` |
| Microsoft sign-in, ownership check | Blocked | Needs an approved Azure app registration; the app shows a clear "not available yet" message |
| Desktop app + Windows installer (Tauri, NSIS) | Implemented | `npm run desktop` in launcher/; app opened and screenshotted (docs/screenshots/launcher/desktop-app-signed-out.png); 3 Rust tests |
| Isolated instance creation (Rust, own data folder) | Implemented | Not yet clickable: the UI only offers it after sign-in |
| Real launch from launcher | Planned | Next milestone |
| Title screen (arena panorama, Stellar menu) | Planned | |

## Later milestones

Everything in SPEC sections 5 (remaining PvP, Builder, Survival, Performance, Personalization, Social) and
release-candidate testing: **Planned**.
