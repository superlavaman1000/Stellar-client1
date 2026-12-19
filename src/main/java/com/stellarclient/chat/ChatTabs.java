package com.stellarclient.chat;

import com.stellarclient.hud.Theme;
import com.stellarclient.gui.Ui;
import com.stellarclient.module.Modules;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
//? if =1.21.4 {
/*import net.minecraft.client.multiplayer.chat.GuiMessageSource;
*///?}
//? if >=26.1 || =1.21.2 || =1.21.6
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.Component;

/** Chat tabs: All, Chat (players), Private (whispers) and System (server and Stellar messages). */
public final class ChatTabs {
	public enum Tab {
		ALL("All"), CHAT("Chat"), PRIVATE("Private"), SYSTEM("System");

		public final String label;

		Tab(String label) {
			this.label = label;
		}
	}

	private static final int TAB_H = 11;
	/** Which tab each shown message belongs to, keyed by the exact component chat holds. */
	private static final Map<Component, Tab> KINDS = Collections.synchronizedMap(new IdentityHashMap<>());
	private static final Map<Tab, Integer> UNREAD = new EnumMap<>(Tab.class);
	private static Tab current = Tab.ALL;
	/** How many wrapped lines chat holds for the open tab; kept up to date by the chat mixin. */
	public static int lineCount;

	private ChatTabs() {
	}

	public static Tab current() {
		return current;
	}

	private static boolean active() {
		return Modules.CHAT.enabled && Modules.CHAT.tabs.get();
	}

	/** Works out a message's tab from the text as it arrived, before Stellar decorated it. */
	//? if >=26.1 || =1.21.2 || =1.21.6 {
	public static Tab classify(Component original, GuiMessageSource source) {
		return classify(original, source == GuiMessageSource.PLAYER);
	}
	//?}
//? if !=1.21.4 {

	/** {@code player}: the message came from a player (not the server or the client itself). */
	public static Tab classify(Component original, boolean player) {
//?} else {
	/*public static Tab classify(Component original, GuiMessageSource source) {
*///?}
		String text = original.getString();
		if (StellarChat.isWhisper(text)) return Tab.PRIVATE;
		//? if !=1.21.4 {
		if (!ChatFilter.bypass && (player || StellarChat.sender(text) != null)) return Tab.CHAT;
		//?} else {
		/*if (!ChatFilter.bypass && (source == GuiMessageSource.PLAYER || StellarChat.sender(text) != null)) return Tab.CHAT;
		*///?}
		return Tab.SYSTEM;
	}

	/** Remembers the tab of a message that is about to be added to chat. */
	public static void record(Component shown, Tab tab) {
		KINDS.put(shown, tab);
		if (KINDS.size() > 400) {
			// Chat keeps at most 100 messages, so old entries can go.
			synchronized (KINDS) {
				var it = KINDS.keySet().iterator();
				while (KINDS.size() > 300 && it.hasNext()) {
					it.next();
					it.remove();
				}
			}
		}
		if (active() && current != Tab.ALL && tab != current) UNREAD.merge(tab, 1, Integer::sum);
	}

	/** Whether a message shows in the current tab. */
	public static boolean accepts(GuiMessage message) {
		if (!active() || current == Tab.ALL) return true;
		return KINDS.getOrDefault(message.content(), Tab.SYSTEM) == current;
	}

	public static void select(Tab tab) {
		if (tab == current) return;
		current = tab;
		UNREAD.remove(tab);
		if (tab == Tab.ALL) UNREAD.clear();
		ChatComponent chat = Minecraft.getInstance().gui.hud.getChat();
		chat.rescaleChat();
		chat.resetChatScroll();
	}

	public static int unread(Tab tab) {
		return UNREAD.getOrDefault(tab, 0);
	}

	/** The top of the tab strip: just above the chat lines on screen. */
	private static int top(int screenHeight) {
		Minecraft mc = Minecraft.getInstance();
		ChatComponent chat = mc.gui.hud.getChat();
		double scale = mc.options.chatScale().get();
		int lineHeight = (int) (9.0 * (mc.options.chatLineSpacing().get() + 1.0));
		int lines = Math.min(lineCount, chat.getLinesPerPage());
		return (int) ((screenHeight - 40) - lines * lineHeight * scale) - TAB_H - 2;
	}

	public static void render(GuiGraphicsExtractor g, Font font, int screenHeight, int mx, int my) {
		if (!active()) return;
		int x = 2, y = top(screenHeight);
		for (Tab tab : Tab.values()) {
			int w = width(font, tab);
			boolean selected = tab == current;
			boolean hover = Ui.inside(mx, my, x, y, w, TAB_H);
			Theme.rounded(g, x, y, w, TAB_H, 2, selected ? Theme.withAlpha(Theme.PRIMARY, 0xCC) : hover ? 0xAA222233 : 0x88000000);
			g.text(font, tab.label, x + 5, y + 2, selected ? 0xFFFFFFFF : Theme.TEXT_DIM, false);
			int unread = unread(tab);
			if (unread > 0) {
				String n = unread > 99 ? "99+" : String.valueOf(unread);
				g.text(font, n, x + 5 + font.width(tab.label) + 3, y + 2, Theme.CYAN, false);
			}
			x += w + 2;
		}
	}

	public static boolean click(Font font, int screenHeight, double mx, double my) {
		if (!active()) return false;
		int x = 2, y = top(screenHeight);
		for (Tab tab : Tab.values()) {
			int w = width(font, tab);
			if (Ui.inside(mx, my, x, y, w, TAB_H)) {
				Ui.click();
				select(tab);
				return true;
			}
			x += w + 2;
		}
		return false;
	}

	private static int width(Font font, Tab tab) {
		int unread = unread(tab);
		String n = unread == 0 ? "" : unread > 99 ? "99+" : String.valueOf(unread);
		return font.width(tab.label) + 10 + (n.isEmpty() ? 0 : font.width(n) + 3);
	}
}
