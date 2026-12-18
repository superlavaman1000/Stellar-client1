package com.stellarclient.inventory;

import com.stellarclient.chat.MacroListScreen;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.KeybindField;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toast;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

/**
 * The Kits screen: one row per saved inventory with its name (type to rename), how much it holds, its key,
 * Load, replace-with-what-you-carry and delete. "Save current" adds your inventory as a new kit.
 */
public final class KitsScreen extends MacroListScreen {
	private static final float KEY_W = 70;

	public KitsScreen(Screen parent) {
		super(parent, Modules.KITS, "KITS", "Save your inventory, load it in creative", "Save current");
		addButton.icon("floppy-disk");
		addButton.tooltip("Save the inventory you carry now as a new kit");
	}

	@Override
	protected List<Node> buildRows() {
		List<Node> out = new ArrayList<>();
		for (Kits.Kit k : Kits.list()) out.add(new Row(k));
		return out;
	}

	@Override
	protected void addItem() {
		Kits.Result r = Kits.saveCurrent(minecraft, "");
		show(r);
		if (!r.ok()) return;
		rebuild();
		list.scrollTo(list.maxScroll(), false);
		// Name the new kit straight away.
		if (rows.getLast() instanceof Row row) root.focus(row.name);
	}

	private void show(Kits.Result r) {
		root.toast(r.ok() ? Toast.success(r.title(), r.message()) : Toast.error(r.title(), r.message()));
	}

	@Override
	protected String hint() {
		return switch (Kits.access(minecraft)) {
			case DENIED -> "Creative mode only: kits load in creative, or in a singleplayer world with cheats on";
			case NONE -> "Join a world to save or load a kit  ·  kits load in creative mode";
			default -> "Loads in creative mode  ·  click a key to bind it (Esc clears)  ·  keys work while Kits is enabled";
		};
	}

	@Override
	protected String emptyTitle() {
		return "No kits yet";
	}

	@Override
	protected String emptyBody() {
		return "Set up your inventory, then press Save current.";
	}

	@Override
	public void onClose() {
		Kits.flush();
		super.onClose();
	}

	@Override
	public void removed() {
		Kits.flush();
		super.removed();
	}

	/** For tests: how many rows the list shows. */
	public int testRowCount() {
		return rows.size();
	}

	/** For tests: presses Save current. */
	public void testSave() {
		addItem();
	}

	/** For tests: presses Load on a row. */
	public void testLoad(int row) {
		((Row) rows.get(row)).load();
	}

	/** For tests: asks to delete a row's kit (opens the confirmation). */
	public void testAskDelete(int row) {
		((Row) rows.get(row)).askDelete();
	}

	/** One kit: its icon, name, size, key and what you can do with it. */
	private final class Row extends Node {
		final Kits.Kit kit;
		final TextField name;
		final KeybindField key;
		final Button load;
		final IconButton replace;
		final IconButton remove;
		private float infoX, infoW;

		Row(Kits.Kit kit) {
			this.kit = kit;
			name = add(new TextField("Kit name"));
			name.maxLength(Kits.MAX_NAME);
			name.setValue(kit.name);
			name.onChange(s -> Kits.rename(kit, s));
			name.onEnter(() -> {
				Kits.flush();
				root.focus(null);
			});
			key = add(new KeybindField(kit::key, kit::setKey));
			load = add(Button.primary("Load", this::load).icon("download-simple"));
			replace = add(new IconButton("floppy-disk", this::replace).style(IconButton.Style.GHOST));
			replace.tooltip("Replace this kit with the inventory you carry now");
			remove = add(new IconButton(Icons.CLOSE, this::askDelete).style(IconButton.Style.GHOST));
			remove.tooltip("Delete this kit");
		}

		void load() {
			show(Kits.apply(minecraft, kit));
		}

		void replace() {
			Modal.confirm(root, "Replace this kit?", "\"" + kit.name + "\" becomes the inventory you carry now.", "Replace", () -> {
				show(Kits.overwrite(minecraft, kit));
			});
		}

		void askDelete() {
			Modal.confirmDanger(root, "Delete kit?", "\"" + kit.name + "\" is removed. You can't undo this.", "Delete", () -> {
				Kits.delete(kit);
				rebuild();
			});
		}

		@Override
		protected void layout() {
			float mid = y + h / 2f;
			float c = Tokens.H_CONTROL;
			remove.bounds(x + w - c, mid - c / 2f, c, c);
			replace.bounds(remove.x - c - 1, mid - c / 2f, c, c);
			float lw = load.prefWidth();
			load.bounds(replace.x - 5 - lw, mid - c / 2f, lw, c);
			key.bounds(load.x - 6 - KEY_W, mid - 7, KEY_W, 14);
			float nx = x + 4 + 16 + 6;
			// The name takes what's left, and the item count sits between it and the key when there's room.
			float room = key.x - 8 - nx;
			infoW = room > 190 ? 52 : 0;
			float nameW = Math.max(60, room - infoW - (infoW > 0 ? 6 : 0));
			name.bounds(nx, mid - c / 2f, nameW, c);
			infoX = name.right() + 6;
		}

		@Override
		protected void draw(Ctx c) {
			rowBackground(c, this);
			// A slot with the kit's first item.
			float sx = x + 4, sy = y + (h - 16) / 2f;
			Paint.rect(c.g, sx - 1, sy - 1, 18, 18, Tokens.R_CONTROL, Tokens.RAISED);
			ItemStack icon = kit.icon(minecraft);
			if (!icon.isEmpty()) c.g.item(icon, Math.round(sx), Math.round(sy));
			else Icons.drawCentered(c.g, "backpack", Icons.Weight.BOLD, sx + 8, sy + 8, Tokens.ICON_MD, Tokens.TEXT_FAINT);
			if (infoW > 0) {
				String info = kit.size() + (kit.size() == 1 ? " item" : " items");
				Text.drawEllipsized(c.g, TextRole.SMALL, info, infoX, y + h / 2f, infoW, Tokens.TEXT_MUTED);
			}
			// The Load button names the real key when the kit has one.
			String bound = kit.keyLabel();
			load.tooltip(bound == null ? "Load this kit over your inventory" : "Load this kit over your inventory (" + bound + ")");
		}

		@Override
		protected void drawOver(Ctx c) {
			// Another bind already on this key: a red rim, and the tooltip says which.
			List<String> clash = kit.unbound() || minecraft == null || key.listening() ? List.of() : Keybinds.conflicts(minecraft, kit.mapping());
			key.tooltip(clash.isEmpty() ? null : "Also used by " + String.join(", ", clash));
			if (!clash.isEmpty()) Paint.outline(c.g, key.x, key.y, key.w, key.h, Tokens.R_CONTROL, 1, Tokens.DANGER);
		}
	}
}
