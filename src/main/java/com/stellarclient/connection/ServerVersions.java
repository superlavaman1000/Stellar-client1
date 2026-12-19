package com.stellarclient.connection;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.module.Modules;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Which Minecraft version Stellar joins a server with. Stellar itself runs on one Minecraft version; with
 * ViaFabricPlus (a separate GPL mod the Stellar Launcher installs next to Stellar) it can also join servers
 * on older versions. This class is the only place that talks to ViaFabricPlus, and only through its public
 * API by reflection, so Stellar loads and works the same without it (every method then says "not here").
 *
 * Two choices decide the version:
 * <ul>
 * <li>each server's own (Edit on the server list): "Auto" or one version. ViaFabricPlus keeps it with the
 *   server in servers.dat;</li>
 * <li>the default (Server Version in the Stellar menu, or Version on the multiplayer screen): used by servers
 *   on Auto and by Direct Connect. "Auto" (the default) finds each server's version from the server list ping.</li>
 * </ul>
 */
public final class ServerVersions {
	public static final String AUTO = "Auto";
	/** The oldest version the picker offers. */
	private static final String OLDEST = "v1_21";
	private static final String MOD_ID = "viafabricplus";

	private static Bridge bridge;
	private static boolean triedBridge;
	private static List<Version> versions;

	private ServerVersions() {
	}

	/** One version servers can be joined with. name is ViaFabricPlus's ("1.21-1.21.1"); handle its ProtocolVersion. */
	public record Version(String name, int protocol, Object handle) {
	}

	/** True when ViaFabricPlus is installed (it may still be starting up). */
	public static boolean installed() {
		return FabricLoader.getInstance().isModLoaded(MOD_ID);
	}

	/** True when ViaFabricPlus is installed and its API answers: the picker works. */
	public static boolean available() {
		return bridge() != null && !versions().isEmpty();
	}

	/** The Minecraft version Stellar runs on, e.g. "26.3". */
	public static String gameVersion() {
		return SharedConstants.getCurrentVersion().name();
	}

	/** Why the picker can't be used, or null when it can. */
	public static String unavailableReason() {
		if (!installed()) {
			return "Joining servers on other Minecraft versions needs ViaFabricPlus. The Stellar Launcher installs it for you: start the game from the Stellar Launcher.";
		}
		if (!available()) return "ViaFabricPlus is installed but isn't ready. Restart the game to use the version picker.";
		return null;
	}

	/** The versions servers can be joined with, newest first: every release from 1.21 to the game's own. */
	public static List<Version> versions() {
		if (versions != null) return versions;
		Bridge b = bridge();
		if (b == null) return List.of();
		try {
			versions = Collections.unmodifiableList(b.joinable());
		} catch (Throwable t) {
			warn("couldn't list the versions", t);
			versions = List.of();
		}
		return versions;
	}

	/** "Auto" followed by every version name, newest first. */
	public static List<String> choices() {
		List<String> out = new ArrayList<>();
		out.add(AUTO);
		for (Version v : versions()) out.add(v.name());
		return out;
	}

	/** The version a saved choice stands for, or null for Auto (or a version ViaFabricPlus no longer has). */
	public static Version find(String choice) {
		if (choice == null || choice.isEmpty() || AUTO.equals(choice)) return null;
		for (Version v : versions()) if (v.name().equals(choice)) return v;
		// Saved under an older name ("26.1-26.1.1" once 26.1.2 joins it): the range that holds it now.
		for (Version v : versions()) {
			for (String part : v.name().split("-")) if (part.equals(choice) || choice.startsWith(part + "-")) return v;
		}
		return null;
	}

	// ------------------------------------------------------------------ the default

	/** The default: "Auto" or a version name. */
	public static String defaultChoice() {
		Version v = find(Modules.SERVER_VERSION.version.get());
		return v == null ? AUTO : v.name();
	}

	/** Sets the default, saves it, and hands it to ViaFabricPlus (unless a server is being played on now). */
	public static void setDefaultChoice(String choice) {
		Version v = find(choice);
		Modules.SERVER_VERSION.version.set(v == null ? AUTO : v.name());
		StellarConfig.save();
		Minecraft mc = Minecraft.getInstance();
		if (mc.getConnection() == null || mc.hasSingleplayerServer()) applyDefault();
	}

	/**
	 * Hands the default to ViaFabricPlus as its target version. Runs when a screen of the server list opens and
	 * before every connection; ViaFabricPlus itself switches to a server's own choice while joining it and
	 * back afterwards.
	 */
	public static void applyDefault() {
		Bridge b = bridge();
		if (b == null || versions().isEmpty()) return;
		Version v = find(defaultChoice());
		try {
			Object want = v == null ? b.autoDetect() : v.handle();
			if (want != null && want != b.target()) b.setTarget(want);
		} catch (Throwable t) {
			warn("couldn't set the target version", t);
		}
	}

	/** The version ViaFabricPlus would use right now ("Auto" when it detects), or null without it. For tests. */
	public static String targetName() {
		Bridge b = bridge();
		if (b == null) return null;
		try {
			Object t = b.target();
			return t == b.autoDetect() ? AUTO : b.name(t);
		} catch (Throwable t) {
			return null;
		}
	}

	// ------------------------------------------------------------------ one server

	/** A server's own choice: "Auto" or a version name. "Auto" without ViaFabricPlus. */
	public static String choiceFor(ServerData server) {
		Bridge b = bridge();
		if (b == null || server == null) return AUTO;
		try {
			Object forced = b.serverVersion(server);
			if (forced == null || forced == b.autoDetect()) return AUTO;
			String name = b.name(forced);
			Version v = find(name);
			return v != null ? v.name() : name;
		} catch (Throwable t) {
			return AUTO;
		}
	}

	/** Sets a server's own choice (on the ServerData; the server list saves it with the server). */
	public static void setChoice(ServerData server, String choice) {
		Bridge b = bridge();
		if (b == null || server == null) return;
		Version v = find(choice);
		try {
			b.setServerVersion(server, v == null ? null : v.handle());
		} catch (Throwable t) {
			warn("couldn't save the server's version", t);
		}
	}

	/** The version the server list ping says the server runs ("1.21.4"), or null before a ping or without ViaFabricPlus. */
	public static String detected(ServerData server) {
		Bridge b = bridge();
		if (b == null || server == null) return null;
		ServerData.State s = server.state();
		if (s != ServerData.State.SUCCESSFUL && s != ServerData.State.INCOMPATIBLE) return null;
		try {
			Object pv = b.byProtocol(server.protocol);
			return pv == null ? null : b.name(pv);
		} catch (Throwable t) {
			return null;
		}
	}

	/** True when "Auto" decides for this server: its own choice is Auto and so is the default. */
	public static boolean autoFor(ServerData server) {
		return AUTO.equals(choiceFor(server)) && AUTO.equals(defaultChoice());
	}

	/** The version name Stellar joins this server with, or null when Auto doesn't know it yet. */
	public static String joinsWith(ServerData server) {
		String own = choiceFor(server);
		if (!AUTO.equals(own)) return own;
		String def = defaultChoice();
		if (!AUTO.equals(def)) return def;
		return detected(server);
	}

	/**
	 * Auto joins a server on any version in the picker, so the server list shouldn't call it incompatible: true
	 * when the ping found a version the picker offers (Minecraft's own check only knows the game's version).
	 */
	public static boolean joinableOnAuto(ServerData server) {
		if (!available() || !autoFor(server)) return false;
		String d = detected(server);
		if (d == null) return false;
		for (Version v : versions()) if (v.name().equals(d)) return true;
		return false;
	}

	/** Short text for the server list row: "Auto · 1.21.4", "Auto" or "1.21.4". Null without ViaFabricPlus. */
	public static String rowLabel(ServerData server) {
		if (!available() || server == null) return null;
		String own = choiceFor(server);
		if (!AUTO.equals(own)) return own;
		String def = defaultChoice();
		if (!AUTO.equals(def)) return def;
		String d = detected(server);
		return d == null ? AUTO : AUTO + " · " + d;
	}

	// ------------------------------------------------------------------ ViaFabricPlus's own buttons

	/**
	 * Stellar's Version buttons replace the ones ViaFabricPlus puts on the multiplayer, Add/Edit Server and
	 * Direct Connect screens, so there is one control: its buttons are set to "none" in its own settings.
	 */
	public static void hideOwnButtons() {
		Bridge b = bridge();
		if (b == null) return;
		try {
			b.hideButtons();
		} catch (Throwable t) {
			warn("couldn't tidy ViaFabricPlus's buttons", t);
		}
	}

	// ------------------------------------------------------------------ plumbing

	private static Bridge bridge() {
		if (bridge != null) return bridge;
		if (!installed()) return null;
		// ViaFabricPlus starts with the game: try again until its API answers, then keep it.
		try {
			Bridge b = new Bridge();
			if (b.api() == null) return null;
			bridge = b;
			hideOwnButtons();
			return bridge;
		} catch (Throwable t) {
			if (!triedBridge) warn("ViaFabricPlus is installed but its API didn't answer", t);
			triedBridge = true;
			return null;
		}
	}

	private static void warn(String what, Throwable t) {
		com.stellarclient.StellarClient.LOGGER.warn("[Stellar] Server version: {}: {}", what, String.valueOf(t));
	}

	/** ViaFabricPlus's public API, looked up by name. */
	private static final class Bridge {
		private final ClassLoader loader = ServerVersions.class.getClassLoader();
		private final Method api;
		private final Method protocolTranslation;
		private final Method settings;
		private final Method targetVersion;
		private final Method setTargetVersion;
		private final Method serverVersion;
		private final Method setServerVersion;
		private final Field autoDetect;
		private final Class<?> protocolVersion;
		private final Method getProtocols;
		private final Method getProtocol;
		private final Method getName;
		private final Method getVersionType;
		private final Method newerThanOrEqualTo;
		private final Method olderThanOrEqualTo;

		Bridge() throws ReflectiveOperationException {
			Class<?> vfp = cls("com.viaversion.viafabricplus.ViaFabricPlus");
			Class<?> apiType = cls("com.viaversion.viafabricplus.api.ViaFabricPlusAPI");
			Class<?> pt = cls("com.viaversion.viafabricplus.api.protocoltranslator.ProtocolTranslation");
			protocolVersion = cls("com.viaversion.viaversion.api.protocol.version.ProtocolVersion");
			api = vfp.getMethod("api");
			protocolTranslation = apiType.getMethod("protocolTranslation");
			settings = apiType.getMethod("settings");
			targetVersion = pt.getMethod("targetVersion");
			setTargetVersion = pt.getMethod("setTargetVersion", protocolVersion);
			serverVersion = pt.getMethod("serverVersion", ServerData.class);
			setServerVersion = pt.getMethod("setServerVersion", ServerData.class, protocolVersion);
			autoDetect = pt.getField("AUTO_DETECT_VERSION");
			getProtocols = protocolVersion.getMethod("getProtocols");
			getProtocol = protocolVersion.getMethod("getProtocol", int.class);
			getName = protocolVersion.getMethod("getName");
			getVersionType = protocolVersion.getMethod("getVersionType");
			newerThanOrEqualTo = protocolVersion.getMethod("newerThanOrEqualTo", protocolVersion);
			olderThanOrEqualTo = protocolVersion.getMethod("olderThanOrEqualTo", protocolVersion);
		}

		private Class<?> cls(String name) throws ClassNotFoundException {
			return Class.forName(name, true, loader);
		}

		Object api() {
			try {
				return api.invoke(null);
			} catch (ReflectiveOperationException | RuntimeException e) {
				return null; // not set up yet
			}
		}

		private Object translation() throws ReflectiveOperationException {
			Object a = api();
			if (a == null) throw new IllegalStateException("ViaFabricPlus isn't set up yet");
			return protocolTranslation.invoke(a);
		}

		Object autoDetect() throws ReflectiveOperationException {
			return autoDetect.get(null);
		}

		Object target() throws ReflectiveOperationException {
			return targetVersion.invoke(translation());
		}

		void setTarget(Object version) throws ReflectiveOperationException {
			setTargetVersion.invoke(translation(), version);
		}

		Object serverVersion(ServerData server) throws ReflectiveOperationException {
			return serverVersion.invoke(translation(), server);
		}

		void setServerVersion(ServerData server, Object version) throws ReflectiveOperationException {
			setServerVersion.invoke(translation(), server, version);
		}

		String name(Object version) throws ReflectiveOperationException {
			return (String) getName.invoke(version);
		}

		/** The known version with this protocol number, or null. */
		Object byProtocol(int protocol) throws ReflectiveOperationException {
			Object pv = getProtocol.invoke(null, protocol);
			if (pv == null) return null;
			Object known = protocolVersion.getMethod("isKnown").invoke(pv);
			return Boolean.TRUE.equals(known) ? pv : null;
		}

		List<Version> joinable() throws ReflectiveOperationException {
			Object oldest = protocolVersion.getField(OLDEST).get(null);
			Object game = byProtocol(SharedConstants.getProtocolVersion());
			List<Version> out = new ArrayList<>();
			if (game == null) return out;
			for (Object pv : (List<?>) getProtocols.invoke(null)) {
				if (!"RELEASE".equals(String.valueOf(getVersionType.invoke(pv)))) continue;
				if (!(Boolean) newerThanOrEqualTo.invoke(pv, oldest) || !(Boolean) olderThanOrEqualTo.invoke(pv, game)) continue;
				int protocol = (Integer) protocolVersion.getMethod("getVersion").invoke(pv);
				out.add(new Version(name(pv), protocol, pv));
			}
			Collections.reverse(out);
			return out;
		}

		void hideButtons() throws ReflectiveOperationException {
			Object a = api();
			if (a == null) return;
			Object s = settings.invoke(a);
			Object general = cls("com.viaversion.viafabricplus.api.settings.Settings").getMethod("general").invoke(s);
			Class<?> generalType = cls("com.viaversion.viafabricplus.api.settings.impl.GeneralSettings");
			Class<?> enumSetting = cls("com.viaversion.viafabricplus.api.settings.base.EnumSetting");
			Class<?> enumValue = cls("com.viaversion.viafabricplus.api.settings.base.EnumSetting$EnumValue");
			Object none = cls("com.viaversion.viafabricplus.api.settings.impl.Orientation").getField("NONE").get(null);
			Method setValue = enumSetting.getMethod("setValue", enumValue);
			for (String button : new String[] {"multiplayerScreenButtonOrientation", "addServerScreenButtonOrientation",
				"directConnectScreenButtonOrientation"}) {
				Object setting = generalType.getMethod(button).invoke(general);
				setValue.invoke(setting, none);
			}
		}
	}
}
