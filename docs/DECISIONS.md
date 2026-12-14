# Decisions

**GUI-scale reference.** The spec's in-game pixel sizes (16 px margins, 112 px keystrokes, 1080 x 680 overlay
at 1920 x 1080) are treated as physical pixels at GUI scale 2. The code works in GUI pixels (half those numbers),
so everything scales with the player's GUI scale like vanilla. Minecraft's "Auto" picks scale 4 at 1080p, which
doubles the physical size; the dev harness sets GUI scale 2 to show the reference layout.

**Overlay size.** 540 x 340 GUI px, capped at 92% of the GUI viewport, so it stays usable at high GUI scales.

**Widget positions.** Stored relative to one of nine anchors, chosen from the screen third the widget's centre
sits in when it is placed. Positions are clamped on every frame, so widgets stay on screen after resolution,
GUI scale or aspect changes (unit-tested across anchors, screens and scales).

**Effects widget replaces vanilla's corner icons** while it is enabled and not hidden (mixin on
`Gui.renderEffects`), so they don't stack. Effects with `showIcon = false` are skipped, like vanilla.

**Ping in singleplayer** shows "local" with an explanation instead of a fabricated number. Multiplayer ping is
the server-reported player-list latency, labelled as such.

**CPS** counts press transitions of the player's actual attack and use bindings (mouse or keyboard), only while
no screen is open, over a rolling 1000 ms window (a press exactly 1000 ms old is out).

**HUD editor Escape = Cancel.** Escape backs out one level, and leaving the editor without Save discards changes.

**Launcher title bar.** 40 px in-app bar with drag region; in the Tauri window it will draw Windows caption
buttons (decorations off). In a browser it shows a "Browser preview" chip instead.

**No fabricated data.** The browser preview backend returns no account, instances, servers or practice
history. Development fixtures exist only in dev builds (`import.meta.env.DEV`), are labelled in the title bar,
and are stripped from production bundles.

**Dev harness.** `dev.stellarclient.dev.DevHarness` runs only in the Fabric development environment and only
when `-Dstellar.dev.autotest` is set. It feeds clicks through `MouseHandler.onPress`, the same entry point
GLFW calls, and drives the real overlay and editor screens.
