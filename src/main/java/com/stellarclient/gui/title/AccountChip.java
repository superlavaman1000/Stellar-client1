package com.stellarclient.gui.title;

import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.SocialClient;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Your account in the top-right corner of the title screen and Esc menu: your face (from your real skin),
 * your name and a status line ("3 friends online" with a green dot, or "Social offline"). No box until
 * hovered, like the icon buttons next to it. {@link #compact} shows only the face.
 */
public class AccountChip extends Node {
	public static final float H = 22;
	private static final float FACE = 14;

	private final Runnable onClick;
	private final Label name = new Label("", TextRole.STRONG);
	private final Label status = new Label("", TextRole.CAPTION);
	public boolean compact;
	private int statusRevision = -1;
	private boolean statusOnline;

	public AccountChip(Runnable onClick) {
		this.onClick = onClick;
		this.h = H;
	}

	private void refresh() {
		name.set(Minecraft.getInstance().getUser().getName());
		boolean online = SocialClient.online();
		if (statusRevision != SocialClient.revision || statusOnline != online) {
			statusRevision = SocialClient.revision;
			statusOnline = online;
			int count = 0;
			for (SocialClient.Friend f : SocialClient.friends) if (f.online()) count++;
			status.set(!online ? (SocialClient.disabledByLauncher() ? "Social off" : "Social offline") : count == 1 ? "1 friend online" : count + " friends online");
		}
	}

	@Override
	public float prefWidth() {
		refresh();
		if (compact) return H;
		return (float) Math.ceil(4 + FACE + 6 + Math.max(name.width(), status.width() + 6) + 7);
	}

	@Override
	public boolean interactive() {
		return onClick != null;
	}

	@Override
	public boolean focusable() {
		return onClick != null;
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		return button == 0;
	}

	@Override
	public void mouseUp(float lx, float ly, int button, boolean inside) {
		if (inside) activate();
	}

	@Override
	public void activate() {
		Sfx.click();
		if (onClick != null) onClick.run();
	}

	@Override
	protected void draw(Ctx c) {
		refresh();
		float hv = hoverAmount();
		if (hv > 0.01f) Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Theme.withAlpha(0xFFFFFF, Math.round(0x1C * hv)));
		float fx = compact ? x + (w - FACE) / 2f : x + 4;
		float fy = y + (h - FACE) / 2f;
		face(c, fx, fy, FACE);
		if (!compact) {
			float tx = fx + FACE + 6;
			float maxW = x + w - 4 - tx;
			name.drawEllipsized(c.g, tx, y + 7.5f, maxW, Tokens.TEXT);
			int dot = statusOnline ? Tokens.SUCCESS : Tokens.TEXT_FAINT;
			Paint.circle(c.g, tx + 2, y + 15.5f, 2, dot);
			Text.drawEllipsized(c.g, TextRole.CAPTION, status.text(), tx + 6, y + 15.5f, maxW - 6,
				statusOnline ? Theme.mix(Tokens.TEXT_MUTED, Tokens.TEXT_BODY, hv) : Tokens.TEXT_FAINT);
		} else if (statusOnline) {
			Paint.circle(c.g, fx + FACE, fy + FACE, 2.5f, Tokens.SUCCESS);
		}
		if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_CONTROL + 1.5f, 1, Tokens.accent());
	}

	/** Your face (and hat layer) cut from the skin texture, with slightly rounded corners. */
	public static void face(Ctx c, float x, float y, float size) {
		PlayerSkin skin = PreviewAvatar.skin();
		//? if >=1.21.9
		var tex = skin.body().texturePath();
		//? else
		//var tex = skin.texture();
		Paint.shadow(c.g, x, y, size, size, 2, 4, 1, 0x55000000);
		Paint.image(c.g, tex, x, y, size, size, 2, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, 0xFFFFFFFF);
		Paint.image(c.g, tex, x, y, size, size, 2, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, 0xFFFFFFFF);
	}
}
