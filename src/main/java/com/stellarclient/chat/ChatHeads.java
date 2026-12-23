package com.stellarclient.chat;

//? if >=1.21.9 {
import com.mojang.authlib.GameProfile;
import com.stellarclient.module.Modules;
import com.stellarclient.streamer.StreamerModule;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.world.item.component.ResolvableProfile;
//?}
import net.minecraft.network.chat.Component;

/**
 * "Player heads" in Stellar Chat: the sender's face in front of a chat line. The head is Minecraft's own
 * player-head text, one character of the message, so wrapping, clicking and hovering keep working by
 * themselves. That kind of text exists since 1.21.9; older versions don't have the option.
 */
public final class ChatHeads {
	private ChatHeads() {
	}

	//? if >=1.21.9 {
	/** The chat line's name part ends here: "Name: hi", "<Name> hi", "[Rank] Name » hi". */
	private static final Pattern NAME_END = Pattern.compile(": | » |> ");
	private static final Pattern NAME = Pattern.compile("(?<![A-Za-z0-9_])[A-Za-z0-9_]{3,16}(?![A-Za-z0-9_])");
	/** Your own whisper, as plugins write it: the name in it is who you wrote to, not who sent it. */
	private static final Pattern OUTGOING = Pattern.compile("(?i)^\\W*(?:(?:to|you whisper to|(?:private )?message to|(?:you|me) to)\\s|(?:you|me)\\s*(?:->|→|➜|➡|»|>))");
	/** How far into a line the name part may reach (ranks and clan tags included). */
	private static final int NAME_PART = 64;

	/** The last player message as the server signed it: its text, who sent it, or the name it was sent under. */
	private static String sentText;
	private static GameProfile sentBy;
	private static String sentAs;

	/** A player message is about to be added to chat. The sender is null for messages without a profile. */
	static void sent(Component message, GameProfile sender, ChatType.Bound bound) {
		if (!Modules.CHAT.enabled || !Modules.CHAT.playerHeads.get()) return;
		sentText = message.getString();
		sentBy = sender;
		sentAs = sender == null && bound != null ? bound.name().getString() : null;
	}

	/** The head to put in front of a message (with a space after it), or null for none. */
	static Component head(String plain) {
		if (!Modules.CHAT.playerHeads.get() || ChatFilter.bypass) return null;
		boolean signed = plain.equals(sentText);
		GameProfile profile = signed ? sentBy : null;
		String name = signed ? sentAs : null;
		sentText = null;
		sentBy = null;
		sentAs = null;
		Minecraft mc = Minecraft.getInstance();
		ClientPacketListener connection = mc.getConnection();
		if (connection == null) return null;
		StreamerModule streamer = Modules.STREAMER;
		if (streamer.enabled && streamer.names.is("Everyone")) return null;
		// The tab list's profile carries the skin, so nothing has to be looked up.
		PlayerInfo online = profile != null ? connection.getPlayerInfo(profile.id()) : name != null ? connection.getPlayerInfo(name) : null;
		if (online == null && profile == null) online = named(connection, plain);
		if (online != null) profile = online.getProfile();
		if (profile == null) return null;
		if (streamer.enabled && !streamer.names.is("Off") && mc.getUser() != null
			&& profile.name().equalsIgnoreCase(mc.getUser().getName())) return null;
		PlayerSprite sprite = new PlayerSprite(ResolvableProfile.createResolved(profile), true);
		// The empty text version keeps "[Name head]" out of the log and copied lines.
		//? if >=26.1 {
		MutableComponent head = Component.object(sprite, Component.empty());
		//?} else
		/*MutableComponent head = Component.object(sprite);*/
		return head.withStyle(Style.EMPTY.withColor(0xFFFFFF).withShadowColor(0)).append(Component.literal(" "));
	}

	/** The one online player named in front of the message text, or null when there is none or more than one. */
	private static PlayerInfo named(ClientPacketListener connection, String plain) {
		if (OUTGOING.matcher(plain).find()) return null;
		String sender = StellarChat.sender(plain);
		PlayerInfo found = sender == null ? null : connection.getPlayerInfo(sender);
		if (found != null) return found;
		Matcher end = NAME_END.matcher(plain);
		if (!end.find() || end.start() > NAME_PART) return null;
		Matcher m = NAME.matcher(plain).region(0, end.start());
		while (m.find()) {
			PlayerInfo info = connection.getPlayerInfo(m.group());
			if (info == null || info == found) continue;
			if (found != null) return null;
			found = info;
		}
		return found;
	}
	//?}

	/** The head {@link #head} made: a player head with just the space after it (servers can send heads too). */
	private static boolean isHead(Component part) {
		//? if >=1.21.9 {
		return part.getContents() instanceof ObjectContents && part.getSiblings().size() == 1 && part.getSiblings().getFirst().getString().equals(" ");
		//?} else
		/*return false;*/
	}

	/** A shown line's text without the head Stellar put in front of it. */
	static String text(Component shown) {
		boolean any = false;
		for (Component part : shown.getSiblings()) any |= isHead(part);
		if (!any) return shown.getString();
		StringBuilder out = new StringBuilder(shown.plainCopy().getString());
		for (Component part : shown.getSiblings()) if (!isHead(part)) out.append(part.getString());
		return out.toString();
	}
}
