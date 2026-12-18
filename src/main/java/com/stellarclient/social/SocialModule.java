package com.stellarclient.social;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import net.minecraft.client.Minecraft;

/** Stellar Social: friends, parties, messages and seeing other Stellar players' cosmetics. */
public class SocialModule extends Module {
	public final ModeSetting status = add(new ModeSetting("status", "Status", "Online", "Online", "Do Not Disturb", "Invisible"));
	public final BooleanSetting shareServer = add(new BooleanSetting("share_server", "Let friends see which server I'm on", true));
	public final BooleanSetting friendAlerts = add(new BooleanSetting("friend_alerts", "Alert when friends come online", true));
	public final BooleanSetting chatMessages = add(new BooleanSetting("chat_messages", "Show messages and party chat in chat", true));

	private boolean lastShare = true;
	private String lastStatus = "Online";

	public SocialModule() {
		super("social", "Stellar Social", "Friends, parties and messages with other Stellar players. Open with /stellar or the Friends button.",
			Category.MULTIPLAYER, true);
	}

	/** The status as Stellar Social names it: online, busy or invisible. */
	public String statusId() {
		return switch (status.get()) {
			case "Do Not Disturb" -> "busy";
			case "Invisible" -> "invisible";
			default -> "online";
		};
	}

	/** Do Not Disturb: no social toasts or sounds; messages wait in the Friends screen and chat. */
	public boolean doNotDisturb() {
		return status.is("Do Not Disturb");
	}

	@Override
	protected void onEnable() {
		SocialClient.start();
	}

	@Override
	protected void onDisable() {
		SocialClient.stop();
	}

	@Override
	public void tick(Minecraft mc) {
		if (enabled) RecentPlayers.tick(mc);
		if (shareServer.get() != lastShare || !status.get().equals(lastStatus)) {
			lastShare = shareServer.get();
			lastStatus = status.get();
			SocialClient.updatePresence(com.stellarclient.config.Profiles.currentKey(mc));
		}
	}
}
