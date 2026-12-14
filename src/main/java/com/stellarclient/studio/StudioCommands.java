package com.stellarclient.studio;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.stellarclient.social.Notifications;
import java.io.File;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Util;

/** /stellar studio [open|copy <screenshot>], and the buttons added to "Saved screenshot as ...". */
public final class StudioCommands {
	private StudioCommands() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("stellar")
			.then(literal("studio")
				.executes(c -> open(null))
				.then(literal("open").then(argument("name", StringArgumentType.greedyString())
					.executes(c -> open(StringArgumentType.getString(c, "name")))))
				.then(literal("copy").then(argument("name", StringArgumentType.greedyString())
					.executes(c -> copy(StringArgumentType.getString(c, "name"))))))));
	}

	private static int open(String name) {
		Minecraft mc = Minecraft.getInstance();
		File file = name == null ? null : Screenshots.byName(name);
		mc.execute(() -> mc.gui.setScreen(new StudioScreen(null).select(file)));
		return 1;
	}

	private static int copy(String name) {
		File file = Screenshots.byName(name);
		if (file == null) {
			Notifications.chat(Component.literal("That screenshot is gone.").withStyle(ChatFormatting.GRAY));
			return 0;
		}
		copyAsync(file, true);
		return 1;
	}

	static void copyAsync(File file, boolean announce) {
		Util.ioPool().execute(() -> {
			boolean ok = Screenshots.copy(file);
			Minecraft.getInstance().execute(() -> {
				if (ok && announce) Notifications.toast("Stellar Studio", "Screenshot copied to the clipboard.", 0xFF22D3EE);
				if (!ok) Notifications.toast("Stellar Studio", "Couldn't copy on this system.", 0xFFF87171);
			});
		});
	}

	/** Adds [Copy] and [Studio] to the "Saved screenshot as ..." message; returns the message unchanged otherwise. */
	public static Component decorate(Component message) {
		if (!(message.getContents() instanceof TranslatableContents t) || !t.getKey().equals("screenshot.success") || t.getArgs().length == 0) return message;
		StudioModule studio = com.stellarclient.module.Modules.STUDIO;
		String name = t.getArgs()[0] instanceof Component c ? c.getString() : String.valueOf(t.getArgs()[0]);
		File file = Screenshots.byName(name);
		if (file == null) return message;
		ShotLocations.record(file.getName());
		if (studio.watermark.get()) {
			boolean copy = studio.autoCopy.get();
			net.minecraft.util.Util.ioPool().execute(() -> {
				Watermark.apply(file);
				if (copy) copyAsync(file, true);
			});
		} else if (studio.autoCopy.get()) {
			copyAsync(file, true);
		}
		if (!studio.chatButtons.get()) return message;
		MutableComponent out = message.copy();
		out.append(button(" [Copy]", "/stellar studio copy " + name, "Copy this screenshot to the clipboard", ChatFormatting.AQUA));
		out.append(button(" [Studio]", "/stellar studio open " + name, "Open it in Stellar Studio", ChatFormatting.LIGHT_PURPLE));
		return out;
	}

	private static Component button(String label, String command, String hover, ChatFormatting color) {
		return Component.literal(label).withStyle(Style.EMPTY.withColor(color)
			.withClickEvent(new ClickEvent.RunCommand(command))
			.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
	}
}
