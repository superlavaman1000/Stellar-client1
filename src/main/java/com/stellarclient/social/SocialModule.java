package com.stellarclient.social;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;

/** Stellar Social: friends, parties, messages and seeing other Stellar players' cosmetics. */
public class SocialModule extends Module {
	public final BooleanSetting shareServer = add(new BooleanSetting("share_server", "Show friends which server I'm on", true));
	public final BooleanSetting friendAlerts = add(new BooleanSetting("friend_alerts", "Alert when friends come online", true));
	public final BooleanSetting chatMessages = add(new BooleanSetting("chat_messages", "Show messages and party chat in chat", true));

	private boolean lastShare = true;

	public SocialModule() {
		super("social", "Stellar Social", "Friends, parties and messages with other Stellar players. Open with /stellar or the Friends button.",
			Category.MULTIPLAYER, true);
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
		if (shareServer.get() != lastShare) {
			lastShare = shareServer.get();
			SocialClient.updatePresence(com.stellarclient.config.Profiles.currentKey(mc));
		}
	}
}
