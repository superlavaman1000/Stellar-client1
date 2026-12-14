# Version matrix

Only versions in the **Verified** column may be advertised.

| Component | Pinned | Source | Verified |
| --- | --- | --- | --- |
| Minecraft | 1.21.1 | Mojang (downloaded by Loom in dev, by the launcher at runtime; never shipped) | Dev launch, world load, HUD, overlay, editor, restart persistence: 2026-12-13 |
| Fabric Loader | 0.20.1 | meta.fabricmc.net (latest stable for 1.21.1 on 2026-12-13) | same run |
| Fabric API | 0.116.19+1.21.1 | Modrinth (latest for 1.21.1 on 2026-12-13) | same run |
| Mappings | Mojang official | Loom `officialMojangMappings()` (dev only, not redistributed) | builds |
| Fabric Loom | 1.19-SNAPSHOT (`fabric-loom-remap`) | Official fabric-example-mod `1.21` branch | builds |
| Gradle | 9.8.2 (wrapper jar SHA-256 checked against services.gradle.org) | Official template | builds |
| Java (game) | 21 (Temurin 21.0.11) | Gradle toolchain | runs |
| Java (Gradle daemon) | 25 (Temurin 25.0.3) | `gradle/gradle-daemon-jvm.properties`; Loom 1.19 refuses older JVMs | builds |
| Launcher UI | React 18.3.1, Vite 5.4.11, TypeScript 5.6.3, Vitest 2.1.8 | npm | tests and build pass |
| Fonts | Inter 5.1.0, Space Grotesk (variable) 5.1.0 | @fontsource, SIL Open Font License 1.1 | bundled locally |
| Rust | 1.100.1 stable (x86_64-pc-windows-msvc) | Installed via rustup; hello-world build verified | installed |
| Tauri | 2.x (planned) | Rust ready; shell not scaffolded yet | not built |

Not verified yet: a launch through the Stellar launcher itself, the production (non-dev) mod jar
in a real Fabric install, multiplayer ping on a real server.
