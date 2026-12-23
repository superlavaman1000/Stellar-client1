# How fast Stellar is

Measured on 23 December 2026 on one PC (NVIDIA RTX 4060 Ti, Windows 11), Minecraft 26.3, 1920 x 1080, no FPS limit,
OpenGL, together with Sodium, Lithium, FerriteCore, EntityCulling and ImmediatelyFast. "Before" is 0.12.7.

Before and after were run in turn, three times each. The table has the middle one of the three.

| Scene | FPS before | FPS now | Slowest 1% before | Slowest 1% now |
|---|---|---|---|---|
| Everything of Stellar switched off | 1148 | 1124 | 444 | 473 |
| A fresh install's settings | 1089 | 1085 | 338 | 366 |
| Server with a sidebar scoreboard | 874 | 983 | 318 | 428 |
| Every HUD module on | 552 | 883 | 220 | 344 |
| 40 players in view, no cosmetics | 679 | 692 | 268 | 306 |
| 40 players in view, all wearing cosmetics | 24 | 219 | 19 | 128 |

The same code differs by up to about 15% from one run to the next, so only the last case, the full HUD and probably
the sidebar are real differences. The others are the same as before.

Two numbers that hardly vary between runs:

| | Before | Now |
|---|---|---|
| Time Stellar's HUD takes per frame, fresh install | 3.2 µs | 1.2 µs |
| The same with every HUD module on | 389 µs | 69 µs |
| Memory asked for per frame, 40 dressed players | 2.5 MB | 1.0 MB |

## What made the difference

- **Cosmetics.** A detailed hat was up to 20,000 separate little faces, sent again for every player in every frame. Each
  flat layer of a model is now one rectangle with a picture on it (`cosmetics/voxel/Sheet.java`). Faces turned away
  from the camera are left out.
- **Glass in cosmetics.** The game has to sort see-through faces, which is slow. They are now small tiles, and all
  models share one picture. Keep it that way: large pieces are sorted wrongly, and a picture per model means one
  player's wings can hide the next one's.
- **HUD.** Texts, their widths and backgrounds are kept until they change, instead of being made again every frame.
- **Map, chat and badges.** Map files are saved on another thread, and lookups are remembered.

## Not proven

- **Other PCs.** Everything here is from one fast PC. A slower processor should gain in the same places, but nobody has
  measured it.
- **Vulkan and other Java settings.** We tried both. The differences were smaller than the noise, so the defaults were
  left alone.
- **Shader packs.** Not measured.
- **Input delay.** Not measured.

## Measuring it yourself

```
STELLAR_BENCH_MODS=<folder with Sodium and so on> ./gradlew :26.3:runClientBench
```

The result is in `build/run/clientBench/bench-result.json`. The game opens a window and plays by itself for a few
minutes. Keep the PC otherwise idle, and throw away the first run after a clean checkout: its world is still being made.

| Setting | Meaning |
|---|---|
| `STELLAR_BENCH_ONLY=HUD_ALL,PLAYERS` | Only these scenes (OFF, DEFAULTS, HUD_ALL, SIDEBAR, PLAYERS_OFF, PLAYERS) |
| `STELLAR_BENCH_ROUNDS=3` | How often each scene is measured |
| `STELLAR_BENCH_JVM="..."` | Extra Java settings |

To compare two versions, run them in turn (old, new, old, new) and never all of one first. The PC gets faster and slower
over an hour by more than most changes are worth.

## When a game test hangs at the end

On 26.1 and 26.2 a game test can stop at "Stopping singleplayer server as player logged out" after every check has
passed. The game waits for the server and the server waits for the game, inside Fabric's test framework, which keeps the
two in step. A normal game has no such step. Stop the run and read the checks in its log.
