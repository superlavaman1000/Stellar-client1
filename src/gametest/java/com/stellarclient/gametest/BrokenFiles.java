package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stellarclient.config.SafeFiles;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticIcons;
import com.stellarclient.cosmetics.CosmeticTextures;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

/** STELLAR_GAMETEST_ONLY=brokenfiles: a settings file cut off by a crash, one bad value in it, and a Turkish PC. */
final class BrokenFiles {
	private BrokenFiles() {
	}

	static void run(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			try {
				check();
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		});
	}

	private static void check() throws IOException {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("stellar.json");
		Module fps = com.stellarclient.hud.StellarHud.MODULES.get(0), last = Modules.all().get(Modules.all().size() - 1);
		boolean fpsWas = fps.enabled, lastWas = last.enabled;
		String good = Files.readString(file);
		try {
			fps.enabled = !fpsWas;
			last.enabled = !lastWas;
			StellarConfig.save();
			String saved = Files.readString(file);

			// The game died halfway through saving.
			Files.writeString(file, saved.substring(0, saved.length() / 2));
			fps.enabled = fpsWas;
			last.enabled = lastWas;
			StellarConfig.load();
			check(fps.enabled != fpsWas && last.enabled != lastWas, "Settings were lost after a cut-off save");
			check(JsonParser.parseString(Files.readString(file)).isJsonObject(), "The settings file wasn't repaired");

			// One value of the wrong kind in the first module: everything after it must still load.
			JsonObject root = JsonParser.parseString(saved).getAsJsonObject();
			Module first = Modules.all().get(0);
			root.getAsJsonObject("modules").addProperty(first.id(), "broken");
			Files.writeString(file, root.toString());
			last.enabled = lastWas;
			StellarConfig.load();
			check(last.enabled != lastWas, "One bad value reset the modules after it");

			Path empty = file.resolveSibling("stellar-test.json");
			SafeFiles.write(empty, "[1]");
			SafeFiles.write(empty, "[1,2]");
			Files.writeString(empty, "");
			String back = SafeFiles.read(empty, text -> text.isEmpty() ? null : text);
			check("[1,2]".equals(back), "An empty file didn't fall back to its last good version: " + back);
			SafeFiles.delete(empty);
			check(SafeFiles.read(empty, text -> text) == null, "A deleted file came back");
		} finally {
			fps.enabled = fpsWas;
			last.enabled = lastWas;
			SafeFiles.write(file, good);
		}

		// In Turkish "I" becomes "ı" in lower case, which isn't allowed in a texture's name.
		Locale locale = Locale.getDefault();
		try {
			Locale.setDefault(Locale.forLanguageTag("tr-TR"));
			for (Cosmetic c : Cosmetic.values()) {
				if (c.slot == Cosmetic.Slot.CAPE) CosmeticTextures.cape(c);
				else CosmeticIcons.icon(c);
			}
		} finally {
			Locale.setDefault(locale);
		}
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
//?}
