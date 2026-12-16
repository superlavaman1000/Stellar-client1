# Stellar UI toolkit

The shared building blocks for the Feather-style screens (package `com.stellarclient.ui`). Build every new
screen from these pieces instead of drawing with `GuiGraphicsExtractor` directly, so all screens look,
move and sound the same. Open `/stellar uidemo` in game to see every widget live
(`ui/demo/UiDemoScreen.java` is also the best code example).

Units are **GUI px** (the space `Screen.width/height` use). All sizes are Feather v2's 1080p pixels
halved, so they match Feather at GUI scale 2 on a 1080p window.

## Rules

1. **Colours, sizes, radii and timings come from `Tokens`.** No hard-coded hex values in screens
   except one-off art. The accent is `Tokens.accent()` (the user's Stellar theme, default purple).
2. **Text goes through `Text` / `Label` / `TextBlock`** (Nunito Sans). Never `g.text(font, ...)` with the
   vanilla font in a menu. HUD elements and the HUD editor's element labels stay vanilla.
3. **Shapes go through `Paint`** (rounded rects, outlines, shadows, gradients, images). It uses the SDF
   shader and falls back to plain fills on its own; never call the pipelines yourself.
4. **Icons go through `Icons`** with a name constant or `Icons.module(module)`; never load icon PNGs yourself.
5. **Sounds go through `Sfx`** (widgets already play theirs). Don't call `StellarSounds` from screens.
6. **Animations use `Tween` / `Spring`** and frame time (`ctx.dt`), never tick counts. They snap
   automatically when Reduce motion is on.
7. **One primary button per view.** Destructive actions (Delete, Remove, Block, Leave, anything you can't
   undo) ask first with `Modal.confirmDanger`, whose confirm button is red; `Modal.confirm` (accent) is for
   the rest.
8. **Never move a control to make room** for a popup: popups are `Overlay`s on top.
9. Screens extend `UiScreen`; build nodes once in the constructor, place them in `layout(w, h)`.

## A screen in 30 lines

```java
public final class ExampleScreen extends UiScreen {
    private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
    private final TextBlock title = root.tree.add(new TextBlock("EXAMPLE", TextRole.HEADING, Tokens.TEXT));
    private final ScrollPanel scroll = root.tree.add(new ScrollPanel());
    private final Stack stack = scroll.add(new Stack(8));
    private final Button done = root.tree.add(Button.primary("Done", this::onClose));

    public ExampleScreen() {
        super(Component.literal("Example"));
        scroll.autoFit = true;                       // content height follows the Stack
        CollapsibleSection s = stack.add(new CollapsibleSection("General").columns(2));
        s.row("Menu blur", Toggle.of(Modules.SETTINGS.menuBlur)).tooltip("Blur the world behind menus");
        s.row("Sound volume", Slider.of(Modules.SETTINGS.uiVolume));
        s.row("Accent", ColorSwatch.of(someColorSetting));
        s.row("Mode", Dropdown.of(someModeSetting));
    }

    @Override
    protected void layout(int w, int h) {
        panel.bounds(w / 2f - 160, 20, 320, h - 40);
        title.bounds(panel.x + 12, panel.y + 10, 200, TextRole.HEADING.lineHeight());
        scroll.bounds(panel.x + 4, panel.y + 32, panel.w - 8, panel.h - 62);
        stack.bounds(panel.x + 12, panel.y + 34, panel.w - 24, stack.prefHeight());
        done.bounds(panel.right() - 12 - 60, panel.bottom() - 26, 60, Tokens.H_CONTROL);
    }
}
```

`UiScreen` gives you: the End backdrop (title screen) or the blurred world (in game), a 200 ms fade +
8 px rise on open, open/close sounds, hover/press/focus state, Tab/Shift+Tab focus, Enter/Space to
activate, Esc to close the top overlay (then the screen), tooltips, toasts and cursor shapes.
It is not a pause screen. Set `sounds = false` for sub-pages that swap inside one screen;
`worldDim` sets the in-world dim (default 0.25).

## Settings (Client settings page, `StellarSettingsModule`)

| Setting | Read it with | Effect |
|---|---|---|
| Menu blur | `Tokens.menuBlur()` | In game: vanilla blur behind toolkit screens (forced on even if the vanilla Menu Background Blur option is 0). Title: glass panels show the pre-blurred image. Off: plain dark panels. |
| Reduce motion | `Tokens.motion()` (false when on) | Every `Tween`/`Spring` snaps; backdrop holds still; `Ui.animations()` is false too. |
| Interface sound volume | `Tokens.uiVolume()` | Multiplies every `Sfx` event (0..1; 0 when Stellar interface sounds are off). |
| Hover and typing sounds | `Modules.SETTINGS.hoverSounds` | Hover ticks and key clicks only. |
| Smooth shapes | `Tokens.smoothShapes()` | Off = fallback shapes (escape hatch for drivers where the shader breaks). |

## Tokens (`ui/Tokens.java`)

- Colours: `accent() accentHover() accentPressed() accent2() accentDim()`, `PANEL SURFACE RAISED RAISED_HOVER CHIP
  CARD_HOVER CARD_OUTLINE CARD_OUTLINE_HOVER SECTION_OUTLINE HAIRLINE GLASS_TINT`, text `TEXT TEXT_BODY TEXT_LABEL
  TEXT_MUTED TEXT_FAINT`, state `ENABLED_FILL/TEXT DISABLED_FILL/TEXT TOGGLE_* NEW_BADGE DANGER SUCCESS WARNING`,
  `SCRIM TOOLTIP SHADOW SCROLLBAR SLIDER_TRACK KEYBIND_OUTLINE`.
- Radii: `R_PANEL` 3 (panels, cards, popovers), `R_CONTROL` 2 (buttons, fields, chips).
- Spacing: `S_XS..S_XXL` (2, 4, 6, 8, 12, 16), `PAD_PANEL` 12, `PAD_CARD` 10.
- Sizes: `H_CONTROL` 18, `H_SMALL` 14, `H_LARGE` 23, `ROW` 16, toggle 22x12, slider chip 20x10 + track 90,
  swatch 22x11, keybind 66x11, icons `ICON_SM/MD/LG/CARD` 8/10/16/30.
- Motion (ms): `HOVER_MS` 120, `PRESS_MS` 80, `TOGGLE_MS` 150, `OPEN_MS` 200, `PAGE_MS` 180, `STAGGER_MS` 25
  (cap `STAGGER_MAX_MS` 250), `TOOLTIP_DELAY_MS` 350, `TOAST_MS` 3500, `RISE` 8 px.

## Drawing primitives

### `render.Paint` (all static, float coordinates, ARGB colours)
`rect(g,x,y,w,h,r,argb)`, `rect(g,x,y,w,h,argb)`, `gradientV/H(g,x,y,w,h,r,a,b)`, `corners(...)` (per-corner radii),
`pill`, `circle(g,cx,cy,radius,argb)`, `ring(g,cx,cy,radius,width,argb)`, `hline/vline`, `outline(g,x,y,w,h,r,width,argb)`,
`shadow(g,x,y,w,h,r,blur,dy,argb)`, `glow(g,cx,cy,rx,ry,argb)`, `image(g,texture,x,y,w,h,r,u0,v0,u1,v1,tint)` (an image
clipped to a rounded rect). Opacity stack: `pushAlpha(a)/popAlpha()` multiplies everything drawn inside
(nodes use it for fades), `fade(argb)` applies it to a colour.

The SDF shader (`assets/stellar/shaders/core/ui_shape.*`, pipelines in `render/UiPipelines`) is registered as
an *optional* pipeline: `UiPipelines.ready()` probes it once per pipeline cache, and `Paint` uses the fallback
(row-inset fills, stepped shadow) if it failed to compile or the user switched Smooth shapes off.

### `text.Text` / `text.Label` / `text.TextRole`
Roles (em size in GUI px): `CAPTION` 6.5 SemiBold, `SMALL` 7, `BODY` 8, `LABEL` 7.5 SemiBold, `STRONG` 7.5 Bold,
`BUTTON` 8.5 SemiBold, `SUBTITLE` 8.5 Bold, `TITLE` 10 Bold, `HEADING` 12 Bold, `DISPLAY` 18 ExtraBold.
`role.lineHeight()` is the line pitch.

- `Text.draw(g, role, s, x, top, argb)`, `drawMid(... midY ...)` (vertically centred on the cap height),
  `drawCentered(g, role, s, cx, midY, argb)`, `drawRight(... rightX ...)`, `drawEllipsized(g, role, s, x, midY, maxW, argb)`,
  `drawWrapped(g, role, lines, x, top, argb)`, `drawTracked(...)` (letter spacing for CAPS).
- `Text.width(role, s)`, `Text.ellipsize(role, s, maxW)`, `Text.wrap(role, s, maxW)` (cached).
- `Label` caches a string's width and ellipsized form: keep one per static string in a widget.
- Fonts are `ttf` providers per role and GUI scale (`assets/stellar/font/ui_<role>_<scale>.json`, regenerate with
  `tools/ui/make_ui_assets.py fonts`) with `minecraft:default` as fallback for missing glyphs. Text is snapped to
  physical pixels, so it is crisp at every scale. GUI scales above 6 reuse the scale-6 fonts.

### `Icons`
`Icons.draw(g, name, weight, x, y, size, argb)` / `drawCentered(g, name, weight, cx, cy, size, argb)`.
Weights: `FILL` (cards, big icons), `BOLD` (chrome, small), `REGULAR` (large title-screen buttons).
Names: constants (`GEAR SETTINGS SEARCH CLOSE BACK HEART STAR EDIT_HUD MOVE COSMETICS FRIENDS MESSAGES PROFILES
KEYBOARD DISCORD RESET INFO WARNING LOCK CHECK EXTERNAL BELL SPARKLE CAMERA CHEVRON_UP/DOWN GRID ...`) or any of
the 115 Phosphor names in `tools/ui/icons/mapping.json`. Per module: `Icons.module(module)` (falls back to the
category icon), `Icons.category(c)`, `Icons.group(id)`, `Icons.section(id)`. Adding an icon: put the SVGs in
`tools/ui/icons/svg/<weight>/`, list it in `mapping.json`, run `make_ui_assets.py icons` (rebuilds the atlases
and `icons.json`), and add the module/group entry to the maps in `Icons.java` by hand.

### `Sfx`
`Sfx.hover() click() back() open() close() toggle(on) sliderTick(fraction) tab() type() notifySound() success()
error() transition() launch()`. Each event has a rate limit and slight pitch jitter; volume is
`0.5 x Interface sound volume`. Widgets already play the right one; screens only call `transition()`/`launch()`/
`success()`/`error()` for their own actions.

### Motion: `anim.Tween`, `anim.Spring`, `anim.Ease`, `anim.Clock`
`new Tween(0).from(0, 1, Tokens.OPEN_MS, Ease.OUT_CUBIC).delay(ms)`, then `tween.update(ctx.dt)` every frame.
`Spring.hover()/toggle()/smooth()/slow()`, `spring.update(target, dt)`, `snap(v)`. Both snap when Reduce motion is on.
`node.enter(delayMs)` fades and lifts any node in (use for staggered lists: `i * STAGGER_MS`, capped).

### `Backdrop`
`Backdrop.shared().draw(g, mx, my, w, h, dt)` draws the End images (cover-fit, 25 s hold, 1.6 s crossfade, slow drift,
8 px mouse parallax). `glass(g, x, y, w, h, r)` draws a frosted panel using the matching pre-blurred image
(`textures/gui/title/bg/blur/`). `UiScreen` draws the backdrop outside a world; `Panel.Style.GLASS` calls `glass`.

## Node tree (`ui.core`)

`Node` is the base: box `x y w h`, `visible`, `enabled`, `opacity`, `offsetX/Y` (visual only), children
(`add`, `remove`, `clearChildren`), `bounds(x, y, w, h)` (runs `layout()`), `prefWidth()/prefHeight()`,
`tooltip(text)`. Override `draw(Ctx)` (below children), `drawOver(Ctx)` (above), `layout()`, and input:
`mouseDown(lx, ly, button)` (return true to take the press and get `mouseDrag`/`mouseUp(..., inside)`; `button` is
0 left, 1 right, 2 middle: `UiRoot` maps 26.3's SDL numbers 1/3/2 to these),
`scroll`, `keyDown(KeyEvent)`, `charTyped`, `activate()` (Enter/Space), `interactive()`, `focusable()`, `cursor()`.
State: `hoverAmount()` / `pressAmount()` (eased 0..1), `isHovered() isFocused() isPressed()`, `showFocusRing()`.
`Ctx` has `g`, `dt`, `time`, `width`, `height`, `mouseX(node)/mouseY(node)` (scroll-aware), `cursor(type)`.

- `UiRoot`: `tree` (your nodes), `open(overlay)`, `hasOverlay()`, `toast(Toast)`, `focus(node)`, `width()/height()`.
- `UiScreen`: base screen (above).
- `Overlay`: popover/modal layer: `modal`, `dismissOnOutside`, `close()`, `onClose(r)`, `placeNear(anchor box, w, h,
  screenW, screenH)`, override `relayout(screenW, screenH)` to position on open/resize.
- `ScrollPanel`: clipped, smooth wheel scrolling, draggable scrollbar; children are laid out in content space
  (y grows down from the panel's top). `autoFit`, `fitContent()`, `scrollTo(y, instant)`, `reveal(top, bottom)`,
  `edgeFade` (colour to fade the edges into), `step`.
- `Stack(gap)`: vertical list re-laid every frame (children may change height). `WrapRow(gap, lineHeight)`:
  horizontal row that wraps. `Flow`: one-shot helpers `row`, `rowRight`, `column`, `grid`, `columnsFor`.

## Widgets (`ui.widgets`)

| Widget | Make it | Notes |
|---|---|---|
| `Button` | `Button.primary/secondary/ghost/link/danger/destructive(text, onClick)` (`danger` = red text, `destructive` = red fill) | `.icon(name)`, `.large()` (title-screen size), `.alignLeft()`, `.back()` (back sound), `.selected(bool)`, `setText`. Height `H_CONTROL` by default; width `prefWidth()`. |
| `IconButton` | `new IconButton(icon, onClick)` | `.style(RAISED/GHOST/CLOSE)`, `.weight(w)`, `.selected(supplier)`, `.toggleIcon(iconOn, colourOn, supplier)` (favourite heart), `.color(argb)`, `.iconScale(f)`, `setBadge(n)`, `.tooltip(s)`. |
| `Toggle` | `Toggle.of(booleanSetting)` or `new Toggle(get, set)` | 22x12 green switch, centred in its box. |
| `Slider` | `Slider.of(numberSetting)` or `new Slider(min, max, step, get, set)` | Value chip + hairline track + knob; arrows (Shift = x10); `.format(fn)`. |
| `ColorSwatch` | `ColorSwatch.of(colorSetting)` or `new ColorSwatch(get, set)` | `.withAlpha()`, `.chroma(get, set)`; opens `ColorPicker` (SV square, hue, alpha, hex, palette, Chroma switch). `ColorPicker.chroma(speed, offset)` gives the rainbow colour to draw chroma settings. |
| `Segmented` | `Segmented.of(modeSetting)` or `new Segmented(options, get, set)` | 2-5 options, sliding accent block, Left/Right keys. |
| `Dropdown` | `Dropdown.of(modeSetting)` or `new Dropdown(options, get, set)` | List overlay, Up/Down/Enter, scrolls past 8 rows. |
| `KeybindField` | `KeybindField.of(keybind)` or `new KeybindField(get, set)` | Click to listen; key or mouse 3-8 binds; Esc/Backspace/right-click clears. |
| `TextField` | `new TextField(placeholder)` | `.onChange(s)`, `.onEnter(r)`, `.icon(name)`, `.maxLength(n)`, `value()`, `setValue(s)`. Selection, clipboard, Ctrl+arrows. |
| `SearchField` | `new SearchField(placeholder)` | TextField with magnifier and clear (x) button. |
| `Pill` / `FilterTabs` | `new FilterTabs(names, get, set)` | `.icon(tab, icon)`; one pill chosen; tab sound. |
| `ModCard` | `ModCard.of(module, openSettings)` | 150x102: name, heart, big icon (or `.preview(area -> ...)`), gear, Enabled/Disabled; `.markNew(true)`. Lay out with `Flow.grid` or a `WrapRow`. |
| `CollapsibleSection` | `new CollapsibleSection(title).columns(2)` | `.row(label, control)` returns the `SettingRow` (`.tooltip`); `.open(false)`; animates height (put in a `Stack`). |
| `SettingRow` | via `section.row(...)` | Grey label left, control right at its own size. |
| `Panel` | `new Panel(Style.PANEL/GLASS/CARD/NONE)` | Background boxes. `radius`, `shadow`. |
| `TextBlock` | `new TextBlock(text, role, colour)` | Static text; `.wrap()` for paragraphs, `.tracking(px)` for CAPS. |
| `AvatarView` | `new AvatarView().draggable()` | Your skin + cape in a fixed box; follows the mouse, idle sway, drag to spin; `.tryOn(supplier)`. |
| `Tooltip` | `node.tooltip("text")` | Shown by the root after 350 ms. |
| `Toast` | `root.toast(Toast.info/success/error(title, body))` | Bottom-right, slides in, auto-dismiss (hovering pauses the countdown), click to close, plays notify/success/error. In-game toasts from anywhere: `social.Notifications.toast(title, body, colour)` (same look, drawn above every screen). |
| `Modal` | `Modal.confirm(root, title, body, confirmText, onConfirm)`, `Modal.confirmDanger(...)` (red confirm), `Modal.alert(...)`, or `new Modal(title, body)` + `.button(b)` + `.content(node, h)` | Centred over a dim scrim; Esc / outside click closes. |

Every interactive widget has hover, press, disabled (`node.enabled = false` → 40% alpha, no input) and keyboard
focus states, plays its sound and shows the hand cursor (I-beam on text fields).

## Known limits

- `TextField` has no IME pre-edit (composition) support; it takes committed characters only.
- The shape shader (GLSL 330 + `GL_ARB_separate_shader_objects`, explicit locations) is tested on OpenGL and
  Vulkan: `gradlew runClientGameTest -PgraphicsBackend=vulkan`. Vanilla 26.3 loses the Vulkan device when the
  game test resizes the window, so the test skips its window-size shots there.
- Entity previews (`AvatarView`, any `g.entity`) are drawn by vanilla above every GUI layer. `AvatarView` hides
  itself while a modal is open or a popover overlaps it; tooltips and toasts can still pass under it.
- Quick toolkit-only game test: set the environment variable `STELLAR_GAMETEST_ONLY=uikit`.
- Real mouse and keyboard on the main screens (clicks, drags, wheel, Tab/Enter/Space, Esc back to the parent):
  `STELLAR_GAMETEST_ONLY=input` (the `realInput` step). Point at a control in window pixels (GUI px x GUI scale)
  and use `InputConstants.MOUSE_BUTTON_*`: 26.3 numbers the buttons 1 left, 2 middle, 3 right.
- Glass panels on the title screen sample the pre-blurred image, not live content; anything drawn behind a glass
  panel other than the backdrop is not blurred.
