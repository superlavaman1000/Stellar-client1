# Research, December 2026: rival clients, and should Stellar be rewritten?

Read on 22 and 23 December 2026. "Vendor" means the number comes from the maker of the product and nobody else has
repeated it. How fast Stellar itself is, and how that was measured, is in [PERFORMANCE.md](PERFORMANCE.md).

## Should Stellar be rewritten in a faster language?

**No. Stay on Java.** The language isn't what limits the FPS.

- Stellar runs inside Minecraft. Building chunks, drawing the world and running ticks is Mojang's and Sodium's code. A
  Stellar written in Rust or C++ would leave all of that exactly as it is.
- The fastest rivals are Java too. Lunar calls itself a modpack for Minecraft, and Dawn runs as a Fabric or Forge mod.
  Dawn's own list of what made it faster is all "do less work per frame": a lighter HUD, fewer driver calls, less work
  for chat and name tags ([Dawn](https://dawn.gg/community), vendor).
- Sodium, the mod behind most FPS gains, is written in Java. Its big steps came from better algorithms
  ([example](https://github.com/CaffeineMC/sodium/pull/2887)).
- Our own measurements say the same. The worst case we found, a crowd wearing cosmetics, was fixed in Java.

The only thing that could be faster is a whole new Minecraft in another language, and that has been tried:

| | Horizon, a complete Rust rewrite |
|---|---|
| Claim | About 38% more FPS than Java with Sodium ([their report](https://github.com/horizon-rust/horizon/blob/HEAD/benchmarks/perf/windows-9800x3d-5080-2026-10-29.md), vendor) |
| What that is | About 0.12 ms per frame, at 1280x720 on a very fast PC |
| Caveats | It used Vulkan and Java used OpenGL; some of its slowest frames were worse; nobody else has repeated it |
| Price | No Fabric or Forge mod works, so no Sodium, no Iris, nothing from Modrinth |
| Size | Its two busiest authors have about 27,000 commits between them |

This is the strongest argument against our answer, so look again if someone independent repeats that result at normal
settings, or if Horizon can one day run Fabric mods.

Other questions that came up:

- **Kotlin, or another Java engine (GraalVM):** no reason to expect more FPS.
- **Moving single parts to Rust:** the hybrid mods we found report mixed results (one is faster on Vulkan and slower on
  OpenGL). Not proven.
- **A lighter launcher (Tauri instead of Electron):** saves disk space, but the launcher's language doesn't change FPS
  in the game. What did matter was the launcher animating behind the game; that is fixed.
- **Vulkan:** the biggest engine change on the way. It is the default from Minecraft 26.4. Whether it is faster for our
  players is not proven, so Stellar doesn't push anyone to it.

## Who the rivals are

"Dove" could not be found under that name. The closest match is **Dawn**, the new name of Feather Client since 2026
([GamesBeat](https://gamesbeat.com/inpvp-acquires-feather-client-rebrands-as-dawn-exclusive/)). That is our guess.

## What they have that Stellar didn't, and what happened to it

| Feature | Who has it | Stellar now |
|---|---|---|
| Time and weather changer | Lunar, popular mods | Added |
| Chunk borders without F3 | Lunar | Added |
| Stopwatch, own text on the HUD | Lunar | Added |
| Locked slots, hotbar scroll options, scrollable tooltips | Popular mods, Lunar | Added |
| Player heads in chat, longer chat history | Popular mods | Added (heads from 1.21.9) |
| Keystrokes options (size, gap, sneak and sprint, fade) | Lunar, Dawn | Added |
| Choosing the graphics card | Lunar, December 2026 | Added |
| Replay recording and editing | Lunar's Rewind | Offered as an extra: the Flashback mod, downloaded from Modrinth. Its licence doesn't let us ship it |
| "Looks" mods in one place | Popular mods | Offered as extras: 3D Skin Layers, Not Enough Animations |
| Features switched off where a server forbids them | No rival seen advertising it | 11 servers instead of 1, each with its source |
| Hosting your world for friends | Lunar, Dawn | Not built: Minecraft has it itself since 26.2 |
| Shared profiles that stay in sync | Lunar, Dawn | Open. Needs a server part |
| Changing your skin in the launcher | Lunar | Open |
| Motion blur | Popular mods | Open. Costs FPS |
| Tick-based keystrokes, resource pack sets | Dawn | Open |
| Glint colours, item physics, light overlay, action bar mover | Lunar, popular mods | Open |
| Switching mods without a restart | Dawn | Open, and risky: Fabric can't undo a mod's changes |
| Voice chat, controllers, dynamic lights | Good mods exist | Better offered than rebuilt |
| Minecraft 1.8.9 | Lunar, Dawn, Badlion | Not worth it now: a different renderer and a separate set of mods |
| Mac and Linux launcher | Lunar | Open |
| Hypixel SkyBlock tools | Lunar, Badlion | Not advised: Hypixel says to assume that anything not clearly allowed is forbidden |

## Where Stellar can be better than they are

- **No ads and no subscription.** Reviewers complain about the ads in Lunar's launcher; Dawn and Lunar both sell ad-free
  plans.
- **It just starts.** Failed logins and crashes are what reviews of the big clients complain about most. That is why the
  launcher work in this round went into not losing settings, not killing the game and working offline.
- **Fair play by default.** Knowing the rules of each server is something we didn't see any other client advertise.

## Worth doing next

1. Sign the installer. Windows warns about unsigned ones.
2. Have a person check the shop against Mojang's
   [usage guidelines](https://www.minecraft.net/en-us/usage-guidelines). We could not settle that.
3. Shared profiles, a skin changer, and the small visual features in the table.
4. Measure Vulkan against OpenGL, and input delay, on more than one PC. Everything so far was measured on one fast PC;
   weaker ones are where the FPS matters most.
