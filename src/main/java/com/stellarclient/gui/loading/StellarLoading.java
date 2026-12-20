package com.stellarclient.gui.loading;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
// MipmapStrategy and the four-argument TextureMetadataSection came in 1.21.11.
//? if >=1.21.11
import net.minecraft.client.renderer.texture.MipmapStrategy;
//? if >=26.4
/*import net.minecraft.client.renderer.texture.TextureProvider2d;*/
//? if >1.21.2 <26.4
import net.minecraft.client.renderer.texture.ReloadableTexture;
//? if >1.21.2
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Stellar's look for Minecraft's loading screen and window: the wordmark and colours on the loading screen
 * (shown at startup and on every resource reload), the window title and the window icon.
 * <p>
 * The loading screen is drawn while resources are still loading, so the wordmark can't come from the resource
 * manager like other textures. It is read straight from the mod jar, the same way Minecraft loads its own
 * Mojang logo for that screen.
 */
public final class StellarLoading {
	/** The wordmark texture used on the loading screen. */
	public static final Identifier WORDMARK = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "loading/wordmark");
	private static final String WORDMARK_FILE = "/assets/stellar/textures/gui/wordmark.png";
	public static final int WORDMARK_WIDTH = 512;
	public static final int WORDMARK_HEIGHT = 171;

	/** Midnight black, the Stellar background. */
	public static final int BACKGROUND = 0xFF09090F;
	/** Cosmic purple, for the progress bar. */
	public static final int ACCENT_RED = 0x8B, ACCENT_GREEN = 0x5C, ACCENT_BLUE = 0xF6;

	private static final int[] ICON_SIZES = {16, 32, 48, 64, 128, 256};

	private StellarLoading() {
	}

	/**
	 * The window title: Stellar's name in front of Minecraft's own ("Stellar Client 0.12.1 · Minecraft* 26.3 - Singleplayer").
	 * The word Minecraft has to stay in it: Medal and other clip recorders find the game by its window title, and
	 * stopped seeing it when 0.11.5 left the word out.
	 */
	public static String title(String vanilla) {
		return "Stellar Client " + StellarClient.VERSION + (vanilla == null || vanilla.isBlank() ? "" : " · " + vanilla.trim());
	}

	/** The window icon in every size the window may ask for. */
	public static List<IoSupplier<InputStream>> icons() {
		return java.util.Arrays.stream(ICON_SIZES)
			.<IoSupplier<InputStream>>mapToObj(size -> () -> open("/assets/stellar/icons/window/icon_" + size + ".png"))
			.toList();
	}

	private static InputStream open(String path) throws IOException {
		InputStream in = StellarLoading.class.getResourceAsStream(path);
		if (in == null) throw new IOException("Missing " + path + " in the Stellar jar");
		return in;
	}

	/** The wordmark for the loading screen, loaded from the jar rather than the (still loading) resources. */
	//? if <=1.21.2 {
	/*public static final class WordmarkTexture extends net.minecraft.client.renderer.texture.SimpleTexture {
		public WordmarkTexture() {
			super(WORDMARK);
		}

		@Override
		protected TextureImage getTextureImage(ResourceManager resources) {
			try (InputStream in = open(WORDMARK_FILE)) {
				return new TextureImage(new TextureMetadataSection(true, true), NativeImage.read(in));
			} catch (IOException e) {
				return new TextureImage(e);
			}
		}
	}
	*///?}
	//? if >=26.4 {
	/*public static final class WordmarkTexture extends TextureProvider2d {
		@Override
		public TextureContents prepareState(ResourceManager resources, Identifier id) throws IOException {
	*///?}
	//? if >1.21.2 <26.4 {
	public static final class WordmarkTexture extends ReloadableTexture {
		public WordmarkTexture() {
			super(WORDMARK);
		}

		@Override
		public TextureContents loadContents(ResourceManager resources) throws IOException {
	//?}
	//? if >1.21.2 {
			try (InputStream in = open(WORDMARK_FILE)) {
				//? if >=1.21.11 {
				return new TextureContents(NativeImage.read(in), new TextureMetadataSection(true, true, MipmapStrategy.MEAN, 0f));
				//?} else {
				/*return new TextureContents(NativeImage.read(in), new TextureMetadataSection(true, true));
				*///?}
			}
		}
	}
	//?}
}
