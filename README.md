# Stellar Client

An independent, PvP-first Minecraft: Java Edition launcher and in-game client.
Target: **Minecraft 1.21.1 · Fabric · Java 21 · Windows 10/11 x64**.

> Stellar Client is an independent project. It is not affiliated with, endorsed by or connected to Mojang Studios
> or Microsoft. Minecraft is a trademark of Mojang Studios. Stellar does not ship Minecraft files.

Product spec: [docs/SPEC.md](docs/SPEC.md) · Status: [docs/CHECKLIST.md](docs/CHECKLIST.md) ·
Versions: [docs/VERSIONS.md](docs/VERSIONS.md) · Decisions: [docs/DECISIONS.md](docs/DECISIONS.md)

## Layout

| Path | What |
| --- | --- |
| `mod/` | Fabric mod (Java 21, Gradle, Mojang mappings): HUD modules, Right Shift overlay, HUD editor |
| `launcher/` | Desktop launcher UI (React + TypeScript + Vite). The Tauri 2 / Rust shell is not built yet |
| `shared/` | Design tokens, versioned JSON schemas, brand assets shared by both |
| `docs/` | Spec, checklist, version matrix, decisions, screenshots |

## Run

Requirements: JDK 21 **and** JDK 25 (Gradle runs on 25 because Fabric Loom 1.19 needs it; the game runs on 21),
Node 20+.

```sh
# Mod: unit tests, build, then the game in the Fabric dev environment (offline dev account)
cd mod
./gradlew test
./gradlew build                 # jar in mod/build/libs/
./gradlew runClient             # Right Shift opens the overlay in a world

# Scripted end-to-end check (dev environment only): creates a flat test world, takes screenshots,
# edits the HUD through the real editor, then a second run verifies the layout survived a restart.
./gradlew runClient -PstellarAutotest=capture
./gradlew runClient -PstellarAutotest=verify
./gradlew runClient -PstellarAutotest=shots -PstellarWidth=1366 -PstellarHeight=768
#   results: mod/run/stellar-autotest/*-report.txt, screenshots in mod/run/screenshots/

# Launcher UI
cd launcher
npm install
npm test
npm run dev                     # http://localhost:5173 (browser preview: no backend, nothing faked)
#   dev-only state fixtures: ?fixture=ready | signed-in | launching&autolaunch=1 | failed&autolaunch=1&log=1
npm run build
```
