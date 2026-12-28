package com.stellarclient.social;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;

/**
 * The connection to Stellar Social: friends, parties, messages, presence and cosmetics sync.
 * Network work happens on background threads; everything the game reads is updated on the client thread.
 */
public final class SocialClient {
	/** Where Stellar Social runs. Empty until the Stellar servers launch; override with -Dstellar.social.url or STELLAR_SOCIAL_URL. */
	public static final String DEFAULT_URL = "";
	/** The address published in data/social.json: the Social server's tunnel address changes when it restarts. */
	private static volatile String publishedUrl = "";
	/** Failed connection attempts in a row, to look the address up again now and then. */
	private static int failures;
	/** Set once the game first asks to connect; addresses read before then just wait for it. */
	private static volatile boolean begun;

	public enum Status {
		NOT_CONFIGURED("Stellar Social isn't live yet"),
		OFF("Social is turned off"),
		/** The player switched Stellar Social off in the launcher (-Dstellar.social.disabled=true). */
		DISABLED("Stellar Social is switched off in the launcher"),
		CONNECTING("Connecting…"),
		ONLINE("Online"),
		OFFLINE("Stellar Social is offline right now"),
		AUTH_FAILED("Couldn't verify your Minecraft account"),
		/** The Social server still uses the old sign-in; we won't sign in until it's updated. */
		SERVER_OUTDATED("Stellar Social is out of date");

		public final String label;

		Status(String label) {
			this.label = label;
		}
	}

	public record Person(String uuid, String name) {
	}

	public record Friend(String uuid, String name, boolean online, String server, String status, boolean favorite) {
	}

	public record PartyMember(String uuid, String name, boolean online, String server) {
	}

	public record Party(String id, String leader, List<PartyMember> members, List<Person> invites) {
	}

	public record Invite(String id, Person from, int size) {
	}

	public record ChatLine(String from, String text, long at, boolean mine) {
	}

	private static final Gson GSON = new Gson();
	private static final Pattern NONCE = Pattern.compile("^[0-9a-f]{32}$");
	private static final SecureRandom RANDOM = new SecureRandom();
	/** Longest wait between reconnect attempts while Stellar Social can't be reached, in seconds. */
	private static final int MAX_RETRY_DELAY = 300;
	private static final ScheduledExecutorService EXEC = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread t = new Thread(r, "Stellar Social");
		t.setDaemon(true);
		return t;
	});

	private static volatile Status status = Status.NOT_CONFIGURED;
	private static volatile WebSocket socket;
	private static int retryDelay = 3;
	private static boolean reconnectQueued;
	private static long generation;

	// State from the server, only touched on the client thread.
	public static Person self;
	public static List<Friend> friends = List.of();
	public static List<Person> incoming = List.of();
	public static List<Person> outgoing = List.of();
	/** Players you blocked. */
	public static List<Person> blocked = List.of();
	public static Party party;
	public static List<Invite> partyInvites = List.of();
	public static final Map<String, Deque<ChatLine>> DMS = new HashMap<>();
	public static final Deque<ChatLine> PARTY_CHAT = new ArrayDeque<>();
	/** Last reply to something we asked for ("Friend request sent", or an error). */
	public static String lastReply;
	public static boolean lastReplyError;
	public static long lastReplyAt;
	/** Bumped whenever anything changes, so screens can refresh. */
	public static int revision;

	private static String presenceServer;
	private static CompletableFuture<?> sendChain = CompletableFuture.completedFuture(null);

	private SocialClient() {
	}

	public static Status status() {
		return status;
	}

	public static boolean online() {
		return status == Status.ONLINE;
	}

	/** True when the launcher switched Stellar Social off: never connect, send nothing, look nothing up. */
	public static boolean disabledByLauncher() {
		return Boolean.getBoolean("stellar.social.disabled");
	}

	/** What menus that need Stellar Social say while it isn't connected. */
	public static String unavailableText() {
		return disabledByLauncher() ? Status.DISABLED.label : "Stellar Social is offline right now";
	}

	public static String url() {
		String url = System.getProperty("stellar.social.url");
		if (url == null || url.isBlank()) url = System.getenv("STELLAR_SOCIAL_URL");
		if (url == null || url.isBlank()) url = publishedUrl;
		if (url == null || url.isBlank()) url = DEFAULT_URL;
		return url.trim();
	}

	/** Reads the published Social address (built-in, cached, then fresh from GitHub). */
	public static void loadAddress() {
		com.stellarclient.data.StellarData.load("social.json", SocialClient::readAddress);
	}

	private static void readAddress(JsonObject json) {
		String u = json.has("url") && json.get("url").isJsonPrimitive() ? json.get("url").getAsString().trim() : "";
		if (!u.isEmpty() && !u.matches("wss?://\\S+")) return;
		if (u.equals(publishedUrl)) return;
		publishedUrl = u;
		// The server moved (or went live): reconnect to the new address unless we're already connected.
		if (begun && !online()) {
			stop();
			start();
		}
	}

	/** Connects if Social is on and configured; safe to call repeatedly. */
	public static synchronized void start() {
		begun = true;
		if (disabledByLauncher()) {
			status = Status.DISABLED;
			return;
		}
		if (!Modules.SOCIAL.enabled) {
			status = Status.OFF;
			return;
		}
		if (url().isEmpty()) {
			status = Status.NOT_CONFIGURED;
			return;
		}
		if (socket != null || status == Status.CONNECTING) return;
		connect();
	}

	public static synchronized void stop() {
		generation++;
		WebSocket ws = socket;
		socket = null;
		if (ws != null) ws.sendClose(WebSocket.NORMAL_CLOSURE, "bye");
		status = disabledByLauncher() ? Status.DISABLED
			: Modules.SOCIAL.enabled ? (url().isEmpty() ? Status.NOT_CONFIGURED : Status.OFFLINE) : Status.OFF;
		Minecraft.getInstance().execute(SocialClient::clearState);
	}

	private static void clearState() {
		self = null;
		friends = List.of();
		incoming = List.of();
		outgoing = List.of();
		party = null;
		partyInvites = List.of();
		revision++;
	}

	private static synchronized void connect() {
		if (disabledByLauncher()) {
			status = Status.DISABLED;
			return;
		}
		status = Status.CONNECTING;
		long gen = ++generation;
		HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()
			.newWebSocketBuilder()
			.buildAsync(URI.create(url()), new Listener(gen))
			.whenComplete((ws, error) -> {
				synchronized (SocialClient.class) {
					if (gen != generation) {
						if (ws != null) ws.abort();
						return;
					}
					if (error != null) {
						StellarClient.LOGGER.debug("Stellar Social unreachable: {}", error.getMessage());
						scheduleReconnect(Status.OFFLINE);
						return;
					}
					socket = ws;
					User user = Minecraft.getInstance().getUser();
					JsonObject hello = new JsonObject();
					hello.addProperty("t", "hello");
					hello.addProperty("name", user.getName());
					hello.addProperty("uuid", user.getProfileId().toString());
					hello.addProperty("client", "mod");
					hello.addProperty("version", StellarClient.VERSION);
					hello.addProperty("status", Modules.SOCIAL.statusId());
					sendRaw(hello);
				}
			});
	}

	private static synchronized void scheduleReconnect(Status why) {
		socket = null;
		status = why;
		Minecraft.getInstance().execute(SocialClient::clearState);
		if (reconnectQueued || why == Status.AUTH_FAILED || why == Status.SERVER_OUTDATED || disabledByLauncher()) return;
		reconnectQueued = true;
		// Quietly back off (3 s, 6 s, 12 s ... up to 5 min) while it's down: no chat lines or toasts.
		int delay = retryDelay;
		retryDelay = Math.min(MAX_RETRY_DELAY, retryDelay * 2);
		// Every few failures, check whether the server has a new address.
		if (++failures % 3 == 0) com.stellarclient.data.StellarData.fetch("social.json", SocialClient::readAddress);
		EXEC.schedule(() -> {
			synchronized (SocialClient.class) {
				reconnectQueued = false;
				if (socket == null && Modules.SOCIAL.enabled && !url().isEmpty()) connect();
			}
		}, delay, TimeUnit.SECONDS);
	}

	/** Sends one message after the previous one finishes (the WebSocket allows one send at a time). */
	private static synchronized void sendRaw(JsonObject msg) {
		WebSocket ws = socket;
		if (ws == null) return;
		String text = GSON.toJson(msg);
		sendChain = sendChain.handle((ok, error) -> null).thenCompose(x -> ws.sendText(text, true));
	}

	/** Sends a request to Stellar Social. Fields come in name/value pairs. */
	public static void send(String type, Object... fields) {
		if (!online()) return;
		JsonObject msg = new JsonObject();
		msg.addProperty("t", type);
		for (int i = 0; i + 1 < fields.length; i += 2) {
			Object value = fields[i + 1];
			if (value instanceof JsonElement json) msg.add((String) fields[i], json);
			else if (value instanceof Boolean b) msg.addProperty((String) fields[i], b);
			else if (value instanceof Number n) msg.addProperty((String) fields[i], n);
			else if (value != null) msg.addProperty((String) fields[i], String.valueOf(value));
		}
		sendRaw(msg);
	}

	// ---- things the rest of the client calls ----

	/** Shares what server we're on (if the player allows it) with friends and the party. */
	public static void updatePresence(String server) {
		presenceServer = server;
		if (!online()) return;
		String shared = Modules.SOCIAL.shareServer.get() && !Modules.STREAMER.hidesServer() ? server : null;
		send("presence", "server", shared == null ? null : shared.equalsIgnoreCase(com.stellarclient.config.Profiles.SINGLEPLAYER) ? "Singleplayer" : shared, "status", Modules.SOCIAL.statusId());
	}

	/** Shares the outfit from the Wardrobe so other Stellar players see it. */
	public static void syncCosmetics() {
		if (!online()) return;
		JsonObject equipped = new JsonObject();
		for (Cosmetic.Slot slot : Cosmetic.Slot.values()) {
			// a custom sky is only ever on your own screen, so it isn't shared
			if (slot == Cosmetic.Slot.SKY) continue;
			Cosmetic c = Wardrobe.equipped(slot);
			if (c != null) equipped.addProperty(slot.name().toLowerCase(), c.name());
		}
		if (Wardrobe.trimColor() != null) equipped.addProperty("trim_color", Wardrobe.trimColor().name());
		send("cosmetics_set", "equipped", equipped);
	}

	public static void requestCosmetics(Collection<String> uuids) {
		if (!online() || uuids.isEmpty()) return;
		JsonArray array = new JsonArray();
		uuids.forEach(array::add);
		send("cosmetics_get", "uuids", array);
	}

	public static Friend friend(String uuid) {
		for (Friend f : friends) if (f.uuid().equals(uuid)) return f;
		return null;
	}

	public static Friend friendByName(String name) {
		for (Friend f : friends) if (f.name().equalsIgnoreCase(name)) return f;
		return null;
	}

	public static boolean isLeader() {
		return party != null && self != null && party.leader().equals(self.uuid());
	}

	public static Deque<ChatLine> dms(String uuid) {
		return DMS.computeIfAbsent(uuid, k -> new ArrayDeque<>());
	}

	// ---- incoming messages ----

	private static void handle(JsonObject msg) {
		String type = msg.get("t").getAsString();
		switch (type) {
			case "challenge" -> {
				// The server's own serverId is never sent to Mojang: a hostile server could pass a real Minecraft
				// server's id and sign us in there. We hash our own id from the server's nonce and a nonce of ours.
				JsonElement n = msg.get("nonce");
				String nonce = n != null && n.isJsonPrimitive() ? n.getAsString() : null;
				if (nonce == null ||!NONCE.matcher(nonce).matches()) {
					StellarClient.LOGGER.warn("Stellar Social sent an old-style sign-in challenge; not signing in");
					failAuth(Status.SERVER_OUTDATED);
					return;
				}
				// Skipping the Mojang check is only honoured in a development environment.
				boolean dev = FabricLoader.getInstance().isDevelopmentEnvironment() && msg.has("dev") && msg.get("dev").getAsBoolean();
				CompletableFuture.runAsync(() -> {
					try {
						String clientNonce = HexFormat.of().formatHex(randomBytes(16));
						if (!dev) {
							String serverId = joinId(nonce, clientNonce);
							Minecraft mc = Minecraft.getInstance();
							//? if !=1.21.6
							mc.services().sessionService().joinServer(mc.getUser().getProfileId(), mc.getUser().getAccessToken(), serverId);
							//? else
							//mc.getMinecraftSessionService().joinServer(mc.getUser().getProfileId(), mc.getUser().getAccessToken(), serverId);
						}
						JsonObject auth = new JsonObject();
						auth.addProperty("t", "auth");
						auth.addProperty("clientNonce", clientNonce);
						sendRaw(auth);
					} catch (Exception e) {
						StellarClient.LOGGER.warn("Stellar Social sign-in failed: {}", e.getMessage());
						failAuth(Status.AUTH_FAILED);
					}
				}, EXEC);
			}
			case "welcome" -> {
				status = Status.ONLINE;
				retryDelay = 3;
				failures = 0;
				self = person(msg.getAsJsonObject("self"));
				updatePresence(presenceServer);
				syncCosmetics();
				RemoteCosmetics.clear();
			}
			case "state" -> readState(msg);
			case "notify" -> {
				if ("stardust_daily".equals(msg.get("kind").getAsString())) com.stellarclient.cosmetics.Stardust.onDaily(msg);
				else Notifications.onSocial(msg);
			}
			case "wallet" -> com.stellarclient.cosmetics.Stardust.receive(msg);
			case "dm" -> {
				Person from = person(msg.getAsJsonObject("from"));
				boolean mine = self != null && from.uuid().equals(self.uuid());
				String other = mine ? msg.get("to").getAsString() : from.uuid();
				ChatLine line = new ChatLine(from.name(), msg.get("text").getAsString(), msg.get("at").getAsLong(), mine);
				push(dms(other), line);
				if (!mine) Notifications.onDirectMessage(from, line.text());
			}
			case "party_chat" -> {
				Person from = person(msg.getAsJsonObject("from"));
				boolean mine = self != null && from.uuid().equals(self.uuid());
				ChatLine line = new ChatLine(from.name(), msg.get("text").getAsString(), msg.get("at").getAsLong(), mine);
				push(PARTY_CHAT, line);
				Notifications.onPartyChat(line);
			}
			case "cosmetics" -> {
				RemoteCosmetics.receive(msg.getAsJsonObject("players"));
				if (msg.has("gone") && msg.get("gone").isJsonArray()) RemoteCosmetics.forget(msg.getAsJsonArray("gone"));
			}
			case "emote" -> com.stellarclient.emotes.Emotes.receive(msg);
			case "sync_saved" -> com.stellarclient.sync.StellarSync.onSaved(msg.get("at").getAsLong());
			case "sync_data" -> {
				// Restoring replaces files (statistics): let a save of the old ones finish first, or it would land on top.
				com.stellarclient.data.SaveQueue.flush(2000);
				com.stellarclient.sync.StellarSync.onData(msg.get("data").isJsonNull() ? null : msg.get("data"), msg.get("at").getAsLong());
			}
			case "workshop_list" -> com.stellarclient.workshop.Workshop.onList(msg.getAsJsonArray("items"));
			case "workshop_updated" -> com.stellarclient.workshop.Workshop.onUpdated(msg.getAsJsonObject("item"));
			case "workshop_published" -> com.stellarclient.workshop.Workshop.onPublished(msg.getAsJsonObject("item"));
			case "workshop_item" -> com.stellarclient.workshop.Workshop.onItem(msg.getAsJsonObject("item"));
			case "ok", "error" -> {
				lastReply = msg.get("message").getAsString();
				lastReplyError = type.equals("error");
				lastReplyAt = System.currentTimeMillis();
				Notifications.onReply(lastReply, lastReplyError);
			}
			default -> {
			}
		}
		revision++;
	}

	/** Stops trying after a sign-in problem retrying can't fix (bad account, or a Social server too old to sign in safely). */
	private static synchronized void failAuth(Status why) {
		status = why;
		WebSocket ws = socket;
		socket = null;
		generation++;
		if (ws != null) ws.abort();
		Minecraft.getInstance().execute(SocialClient::clearState);
	}

	private static byte[] randomBytes(int n) {
		byte[] bytes = new byte[n];
		RANDOM.nextBytes(bytes);
		return bytes;
	}

	/** The id we join on Mojang's session server: lowercase hex SHA-1 of "stellar-social:" + nonce + ":" + clientNonce. */
	static String joinId(String nonce, String clientNonce) {
		try {
			MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
			return HexFormat.of().formatHex(sha1.digest(("stellar-social:" + nonce + ":" + clientNonce).getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void push(Deque<ChatLine> log, ChatLine line) {
		log.addLast(line);
		while (log.size() > 100) log.removeFirst();
	}

	private static Person person(JsonObject o) {
		return new Person(o.get("uuid").getAsString(), o.get("name").getAsString());
	}

	private static String str(JsonObject o, String key) {
		return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : null;
	}

	private static List<Person> people(JsonArray array) {
		List<Person> out = new ArrayList<>();
		for (JsonElement e : array) out.add(person(e.getAsJsonObject()));
		return out;
	}

	private static void readState(JsonObject msg) {
		self = person(msg.getAsJsonObject("self"));
		List<Friend> fs = new ArrayList<>();
		for (JsonElement e : msg.getAsJsonArray("friends")) {
			JsonObject o = e.getAsJsonObject();
			fs.add(new Friend(str(o, "uuid"), str(o, "name"), o.get("online").getAsBoolean(), str(o, "server"), str(o, "status"),
				o.has("favorite") && o.get("favorite").getAsBoolean()));
		}
		friends = fs;
		incoming = people(msg.getAsJsonArray("incoming"));
		outgoing = people(msg.getAsJsonArray("outgoing"));
		blocked = msg.has("blocked") ? people(msg.getAsJsonArray("blocked")) : List.of();
		if (msg.has("party") && !msg.get("party").isJsonNull()) {
			JsonObject p = msg.getAsJsonObject("party");
			List<PartyMember> members = new ArrayList<>();
			for (JsonElement e : p.getAsJsonArray("members")) {
				JsonObject o = e.getAsJsonObject();
				members.add(new PartyMember(str(o, "uuid"), str(o, "name"), o.get("online").getAsBoolean(), str(o, "server")));
			}
			party = new Party(str(p, "id"), str(p, "leader"), members, people(p.getAsJsonArray("invites")));
		} else {
			if (party != null) PARTY_CHAT.clear();
			party = null;
		}
		List<Invite> invites = new ArrayList<>();
		for (JsonElement e : msg.getAsJsonArray("partyInvites")) {
			JsonObject o = e.getAsJsonObject();
			invites.add(new Invite(str(o, "id"), person(o.getAsJsonObject("from")), o.get("size").getAsInt()));
		}
		partyInvites = invites;
	}

	private static final class Listener implements WebSocket.Listener {
		private final long gen;
		private final StringBuilder buffer = new StringBuilder();

		Listener(long gen) {
			this.gen = gen;
		}

		@Override
		public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
			buffer.append(data);
			if (last) {
				String text = buffer.toString();
				buffer.setLength(0);
				try {
					JsonObject msg = GSON.fromJson(text, JsonObject.class);
					if (msg != null && msg.has("t")) Minecraft.getInstance().execute(() -> {
						if (gen == generation) handle(msg);
					});
				} catch (Exception e) {
					StellarClient.LOGGER.debug("Bad Stellar Social message", e);
				}
			}
			ws.request(1);
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
			synchronized (SocialClient.class) {
				if (gen == generation) scheduleReconnect(code == 4001 ? Status.AUTH_FAILED : Status.OFFLINE);
			}
			return null;
		}

		@Override
		public void onError(WebSocket ws, Throwable error) {
			synchronized (SocialClient.class) {
				if (gen == generation && status != Status.AUTH_FAILED && status != Status.SERVER_OUTDATED) scheduleReconnect(Status.OFFLINE);
			}
		}
	}
}
