package com.stellarclient.ui.demo;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.Stack;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.core.WrapRow;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.AvatarView;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.CollapsibleSection;
import com.stellarclient.ui.widgets.ColorSwatch;
import com.stellarclient.ui.widgets.Dropdown;
import com.stellarclient.ui.widgets.FilterTabs;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.KeybindField;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.ModCard;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.SearchField;
import com.stellarclient.ui.widgets.Segmented;
import com.stellarclient.ui.widgets.Slider;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toast;
import com.stellarclient.ui.widgets.Toggle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * Every toolkit widget on one page ({@code /stellar uidemo}). It changes no real settings: all values
 * live in this screen. Also used by the game test to take the {@code stellar-90-ui-kit-*} screenshots.
 */
public final class UiDemoScreen extends UiScreen {
	private static final float MARGIN = 10;
	private static final float AVATAR_W = 104;

	// Demo state (nothing here touches the real config).
	private boolean toggleA = true;
	private boolean toggleB;
	private double volume = 65;
	private double scale = 1.25;
	private int accentColor = 0xFF8B5CF6;
	private int glassColor = 0x80FFFFFF;
	private boolean chroma;
	private String align = "Center";
	private String quality = "High";
	private InputConstants.Key key = com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(InputConstants.KEY_R);
	private String filter = "All";
	private final boolean[] cardOn = {true, false, true, true};
	private final boolean[] cardFav = {false, false, true, false};

	private final Panel main = root.tree.add(new Panel(Panel.Style.GLASS));
	private final TextBlock title = root.tree.add(new TextBlock("UI TOOLKIT", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final TextBlock subtitle = root.tree.add(new TextBlock("Every widget, live. Nothing here changes your settings.", TextRole.SMALL, Tokens.TEXT_LABEL));
	private final IconButton close = root.tree.add(new IconButton(Icons.CLOSE, this::onClose).style(IconButton.Style.CLOSE).tooltip("Close"));
	private final FilterTabs tabs;
	private final SearchField search = root.tree.add(new SearchField("Search widgets"));
	private final ScrollPanel scroll = root.tree.add(new ScrollPanel());
	private final Stack stack = scroll.add(new Stack(8));

	private final List<Node> buttonsGroup = new ArrayList<>();
	private final List<Node> controlsGroup = new ArrayList<>();
	private final List<Node> cardsGroup = new ArrayList<>();
	private final List<Node> textGroup = new ArrayList<>();

	private final Panel side = root.tree.add(new Panel(Panel.Style.GLASS));
	private final AvatarView avatar = root.tree.add(new AvatarView().draggable());
	private final Button modalButton = root.tree.add(Button.secondary("Modal", this::showModal).icon(Icons.INFO));
	private final Button toastButton = root.tree.add(Button.primary("Toast", this::showToast).icon(Icons.BELL));

	/** Exposed for the game test. */
	public ColorSwatch swatch;
	public Dropdown dropdown;
	public IconButton heart;
	public ModCard firstCard;

	public UiDemoScreen() {
		super(Component.literal("Stellar UI toolkit"));
		tabs = root.tree.add(new FilterTabs(List.of("All", "Buttons", "Controls", "Cards", "Text"), () -> filter, f -> {
			filter = f;
			applyFilter();
		}));
		tabs.icon("Cards", Icons.GRID);
		search.onChange(s -> applyFilter());
		scroll.autoFit = true;
		scroll.bottomPad = 10;
		buildButtons();
		buildControls();
		buildCards();
		buildText();
	}

	// ------------------------------------------------------------------ content

	private TextBlock heading(String text, List<Node> group) {
		TextBlock t = stack.add(new TextBlock(text, TextRole.TITLE, Tokens.TEXT));
		group.add(t);
		return t;
	}

	private void buildButtons() {
		heading("Buttons", buttonsGroup);
		WrapRow row = stack.add(new WrapRow(6, Tokens.H_CONTROL));
		buttonsGroup.add(row);
		row.add(Button.primary("Launch", () -> { }).icon("rocket-launch"));
		row.add(Button.secondary("Settings", () -> { }).icon(Icons.GEAR));
		row.add(Button.ghost("Edit HUD", () -> { }).icon(Icons.EDIT_HUD));
		row.add(Button.link("Reset", () -> { }).back());
		row.add(Button.danger("Delete", () -> { }));
		Button off = row.add(Button.primary("Disabled", () -> { }));
		off.enabled = false;

		WrapRow icons = stack.add(new WrapRow(6, Tokens.H_CONTROL));
		buttonsGroup.add(icons);
		icons.add(new IconButton(Icons.GEAR, () -> { }).tooltip("Raised icon button"));
		icons.add(new IconButton(Icons.SEARCH, () -> { }).style(IconButton.Style.GHOST).tooltip("Ghost icon button"));
		heart = icons.add(new IconButton(Icons.HEART, () -> cardFav[0] = !cardFav[0])
			.toggleIcon(Icons.HEART, 0xFFF2F2F2, () -> cardFav[0]).tooltip("Favourite (two-state icon)"));
		IconButton bell = icons.add(new IconButton(Icons.BELL, () -> { }).tooltip("With a badge"));
		bell.setBadge(3);
		icons.add(new IconButton(Icons.CLOSE, () -> { }).style(IconButton.Style.CLOSE).tooltip("Close style"));
		icons.add(Button.ghost("Large ghost", () -> { }).icon(Icons.FRIENDS).large());
	}

	private void buildControls() {
		heading("Controls", controlsGroup);
		CollapsibleSection s = stack.add(new CollapsibleSection("Appearance").columns(2));
		controlsGroup.add(s);
		s.row("Show background", new Toggle(() -> toggleA, v -> toggleA = v)).tooltip("A Feather-style switch");
		s.row("Text shadow", new Toggle(() -> toggleB, v -> toggleB = v));
		s.row("Volume", new Slider(0, 100, 5, () -> volume, v -> volume = v).format(v -> Math.round(v) + "%"));
		s.row("Scale", new Slider(0.5, 3, 0.05, () -> scale, v -> scale = v).format(v -> String.format(Locale.ROOT, "%.2fx", v)));
		swatch = new ColorSwatch(() -> accentColor, v -> accentColor = v).chroma(() -> chroma, v -> chroma = v);
		s.row("Text colour", swatch);
		s.row("Glass colour", new ColorSwatch(() -> glassColor, v -> glassColor = v).withAlpha());
		s.row("Alignment", new Segmented(List.of("Left", "Center", "Right"), () -> align, v -> align = v));
		dropdown = new Dropdown(List.of("Low", "Medium", "High", "Ultra", "Insane"), () -> quality, v -> quality = v);
		s.row("Quality", dropdown);
		s.row("Keybind", new KeybindField(() -> key, k -> key = k));
		Toggle locked = new Toggle(() -> true, v -> { });
		locked.enabled = false;
		s.row("Locked by server", locked);

		CollapsibleSection f = stack.add(new CollapsibleSection("Fields"));
		controlsGroup.add(f);
		f.row("Name", new TextField("Type something").maxLength(32));
		f.row("Filter", new SearchField("Search"));

		CollapsibleSection folded = stack.add(new CollapsibleSection("Folded section").open(false));
		controlsGroup.add(folded);
		folded.row("Hidden until opened", new Toggle(() -> toggleB, v -> toggleB = v));
	}

	private void buildCards() {
		heading("Mod cards", cardsGroup);
		WrapRow row = stack.add(new WrapRow(8, ModCard.HEIGHT));
		cardsGroup.add(row);
		String[][] mods = {{"Keystrokes", "keystrokes"}, {"Zoom", "zoom"}, {"FPS Display", "fps"}, {"Armor Status", "armor_status"}};
		for (int i = 0; i < mods.length; i++) {
			int k = i;
			ModCard card = row.add(new ModCard(mods[i][0], Icons.module(mods[i][1]), () -> cardOn[k], () -> cardOn[k] = !cardOn[k], () -> { }));
			card.favorite(() -> cardFav[k], () -> cardFav[k] = !cardFav[k]);
			if (i == 0) {
				card.markNew(true);
				firstCard = card;
			}
		}
	}

	private void buildText() {
		heading("Text", textGroup);
		for (TextRole r : TextRole.values()) {
			String size = r.size == Math.floor(r.size) ? Integer.toString((int) r.size) : Float.toString(r.size);
			String sample = r.name().charAt(0) + r.name().substring(1).toLowerCase(Locale.ROOT) + " " + size + "px - The quick brown fox";
			textGroup.add(stack.add(new TextBlock(sample, r, r == TextRole.CAPTION || r == TextRole.SMALL ? Tokens.TEXT_LABEL : Tokens.TEXT_BODY)));
		}
		textGroup.add(stack.add(new TextBlock("Wrapped body text: Nunito Sans is drawn from TTF at the GUI scale's pixel size, so it is crisp at "
			+ "every scale. Lines wrap to the box and widths are measured from the real glyph advances.", TextRole.BODY, Tokens.TEXT_LABEL).wrap()));
	}

	private void applyFilter() {
		String q = search.value().trim().toLowerCase(Locale.ROOT);
		show(buttonsGroup, "Buttons", q, "button icon primary ghost link danger");
		show(controlsGroup, "Controls", q, "toggle slider colour color swatch segmented dropdown keybind field text search section");
		show(cardsGroup, "Cards", q, "mod card heart enabled disabled new");
		show(textGroup, "Text", q, "text font label caption title heading");
		scroll.scrollTo(0, false);
	}

	private void show(List<Node> group, String tab, String query, String words) {
		boolean on = (filter.equals("All") || filter.equals(tab)) && (query.isEmpty() || words.contains(query) || tab.toLowerCase(Locale.ROOT).contains(query));
		for (Node n : group) n.visible = on;
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout(int w, int h) {
		boolean roomForAvatar = w >= 400;
		float mainW = w - MARGIN * 2 - (roomForAvatar ? AVATAR_W + 8 : 0);
		main.bounds(MARGIN, MARGIN, mainW, h - MARGIN * 2);
		float px = main.x + Tokens.PAD_PANEL;
		float pw = mainW - Tokens.PAD_PANEL * 2;
		title.bounds(px, main.y + 10, title.prefWidth(), TextRole.HEADING.lineHeight());
		subtitle.bounds(px, title.bottom(), pw - 30, TextRole.SMALL.lineHeight());
		close.bounds(main.right() - 10 - Tokens.H_CONTROL, main.y + 10, Tokens.H_CONTROL, Tokens.H_CONTROL);
		float rowY = subtitle.bottom() + 8;
		float searchW = Math.min(110, pw * 0.3f);
		search.bounds(px + pw - searchW, rowY, searchW, Tokens.H_CONTROL);
		tabs.bounds(px, rowY, pw - searchW - 6, Tokens.H_CONTROL);
		float sy = rowY + Tokens.H_CONTROL + 8;
		scroll.bounds(main.x + 4, sy, mainW - 8, main.bottom() - 6 - sy);
		stack.bounds(px, sy + 2, pw, stack.prefHeight());

		side.visible = avatar.visible = modalButton.visible = toastButton.visible = roomForAvatar;
		if (roomForAvatar) {
			float sx = main.right() + 8;
			side.bounds(sx, MARGIN, AVATAR_W, h - MARGIN * 2);
			float bw = AVATAR_W - 16;
			toastButton.bounds(sx + 8, side.bottom() - 8 - Tokens.H_CONTROL, bw, Tokens.H_CONTROL);
			modalButton.bounds(sx + 8, toastButton.y - 4 - Tokens.H_CONTROL, bw, Tokens.H_CONTROL);
			float ah = Math.min(130, modalButton.y - side.y - 16);
			avatar.bounds(sx + 8, side.y + 8 + (modalButton.y - side.y - 16 - ah) / 2f, bw, ah);
		}
	}

	// ------------------------------------------------------------------ actions (also driven by the game test)

	public void showModal() {
		Modal m = new Modal("Delete profile?", "This removes the profile and its HUD layout. You can't undo this.");
		m.button(Button.secondary("Cancel", m::close).back());
		m.button(Button.destructive("Delete", m::close));
		root.open(m);
	}

	public void showToast() {
		root.toast(Toast.success("Profile saved", "Your HUD layout is stored."));
		root.toast(Toast.info("Friend online", "A friend joined the game"));
	}

	/** Scrolls so a node in the page is near the top of the visible area (instantly). */
	public void reveal(Node n) {
		scroll.scrollTo(n.y - scroll.y - 30, true);
	}

	/** Opens the colour picker under the "Text colour" swatch (call {@link #reveal} a frame earlier). */
	public void openColorPicker() {
		swatch.activate();
	}

	public void scrollDemo(float y) {
		scroll.scrollTo(y, false);
	}

	public void openDropdown() {
		dropdown.activate();
	}

	public void closeOverlays() {
		while (root.hasOverlay()) root.keyPressed(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
	}

	/** Screen-space centre of a node (for pointing the mouse at it in tests). */
	public float[] centreOf(Node n) {
		return new float[] {n.x - n.scrollOffsetX() + n.w / 2f, n.y - n.scrollOffsetY() + n.h / 2f};
	}
}
