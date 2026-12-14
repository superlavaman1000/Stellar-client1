package com.stellarclient.practice;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.Minecraft;

/** /stellar practice [start|stop] */
public final class PracticeCommands {
	private PracticeCommands() {
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("stellar")
			.then(literal("insights").executes(c -> {
				Minecraft mc = Minecraft.getInstance();
				mc.execute(() -> mc.gui.setScreen(new com.stellarclient.insights.InsightsScreen(null)));
				return 1;
			}))
			.then(literal("practice")
				.executes(c -> {
					Minecraft mc = Minecraft.getInstance();
					mc.execute(() -> mc.gui.setScreen(new PracticeScreen(null)));
					return 1;
				})
				.then(literal("start").executes(c -> {
					Minecraft mc = Minecraft.getInstance();
					mc.execute(() -> PracticeWorld.open(mc));
					return 1;
				}))
				.then(literal("stop").executes(c -> {
					PracticeWorld.stop(Minecraft.getInstance());
					return 1;
				})))));
	}
}
