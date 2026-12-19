package com.stellarclient.practice.hub;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The Combat Hub as version-independent data (docs/MULTIVERSION-HUB.md): no Minecraft chunk or region format,
 * only block states by name, biomes by id and block entities as JSON. One gzip stream:
 *
 * <pre>
 * UTF "STELLAR-HUB", int format (1)
 * int n, n bytes: the header, UTF-8 JSON (palettes, world settings, marker files)
 * int chunks; per chunk: int x, int z, long hash, int n, n bytes body
 * int n, n bytes: the block entities, a UTF-8 JSON array
 * </pre>
 *
 * A chunk body: varint sections; per section: signed byte y, varint P, P varints (indexes into the header's
 * "blocks" palette), if P > 1 run-length pairs (varint run, varint local index) covering the 4096 blocks in
 * Minecraft's y-z-x order; then varint B, B varints (into "biomes"), if B > 1 64 bytes of local indexes (y-z-x of
 * the 4x4x4 biome cells). The hash covers the body and the chunk's block entities (canonical JSON), so a built
 * world can be checked against the map it came from.
 *
 * Plain Java and Gson only: this class works the same in every Minecraft version.
 */
public final class HubData {
	public static final String MAGIC = "STELLAR-HUB";
	public static final int FORMAT = 1;
	public static final String RESOURCE = "/assets/stellar/practice/orbit-hub.hub";
	public static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	public final JsonObject header;
	public final String[] blocks;
	public final String[] biomes;
	/** By ChunkPos-style key (x low 32 bits, z high 32 bits), in file order. */
	public final Map<Long, Chunk> chunks;
	public final JsonArray blockEntities;

	public record Chunk(int x, int z, long hash, byte[] body) {
	}

	public HubData(JsonObject header, Map<Long, Chunk> chunks, JsonArray blockEntities) {
		this.header = header;
		this.chunks = chunks;
		this.blockEntities = blockEntities;
		this.blocks = strings(header.getAsJsonArray("blocks"));
		this.biomes = strings(header.getAsJsonArray("biomes"));
	}

	private static String[] strings(JsonArray a) {
		String[] out = new String[a.size()];
		for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsString();
		return out;
	}

	public static long key(int x, int z) {
		return (x & 0xFFFFFFFFL) | (z & 0xFFFFFFFFL) << 32;
	}

	public Chunk chunk(int x, int z) {
		return chunks.get(key(x, z));
	}

	/** The map Stellar ships, or null when the jar has none. */
	public static HubData bundled() throws IOException {
		try (InputStream in = HubData.class.getResourceAsStream(RESOURCE)) {
			return in == null ? null : read(in);
		}
	}

	public static HubData read(InputStream raw) throws IOException {
		DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw, 1 << 16), 1 << 16));
		if (!MAGIC.equals(in.readUTF())) throw new IOException("not a Stellar hub file");
		int format = in.readInt();
		if (format != FORMAT) throw new IOException("hub format " + format + ", this Stellar reads " + FORMAT);
		JsonObject header = JsonParser.parseString(new String(bytes(in), StandardCharsets.UTF_8)).getAsJsonObject();
		int n = in.readInt();
		Map<Long, Chunk> chunks = new LinkedHashMap<>();
		for (int i = 0; i < n; i++) {
			int x = in.readInt(), z = in.readInt();
			long hash = in.readLong();
			chunks.put(key(x, z), new Chunk(x, z, hash, bytes(in)));
		}
		JsonArray bes = JsonParser.parseString(new String(bytes(in), StandardCharsets.UTF_8)).getAsJsonArray();
		return new HubData(header, chunks, bes);
	}

	private static byte[] bytes(DataInputStream in) throws IOException {
		byte[] b = new byte[in.readInt()];
		in.readFully(b);
		return b;
	}

	public void write(OutputStream raw) throws IOException {
		GZIPOutputStream gz = new GZIPOutputStream(raw, 1 << 16) {
			{
				def.setLevel(9);
			}
		};
		DataOutputStream out = new DataOutputStream(gz);
		out.writeUTF(MAGIC);
		out.writeInt(FORMAT);
		bytes(out, GSON.toJson(header).getBytes(StandardCharsets.UTF_8));
		out.writeInt(chunks.size());
		for (Chunk c : chunks.values()) {
			out.writeInt(c.x);
			out.writeInt(c.z);
			out.writeLong(c.hash);
			bytes(out, c.body);
		}
		bytes(out, GSON.toJson(blockEntities).getBytes(StandardCharsets.UTF_8));
		out.flush();
		gz.finish();
	}

	private static void bytes(DataOutputStream out, byte[] b) throws IOException {
		out.writeInt(b.length);
		out.write(b);
	}

	/** The block entities of each chunk, by chunk key. */
	public Map<Long, List<JsonObject>> blockEntitiesByChunk() {
		Map<Long, List<JsonObject>> out = new LinkedHashMap<>();
		for (JsonElement e : blockEntities) {
			JsonObject o = e.getAsJsonObject();
			JsonArray p = o.getAsJsonArray("pos");
			out.computeIfAbsent(key(p.get(0).getAsInt() >> 4, p.get(2).getAsInt() >> 4), k -> new ArrayList<>()).add(o);
		}
		return out;
	}

	// ------------------------------------------------------------------ chunk bodies

	/** Writes chunk bodies section by section. */
	public static final class ChunkWriter {
		private final ByteArrayOutputStream out = new ByteArrayOutputStream();
		private final List<byte[]> sections = new ArrayList<>();

		/** blocks: 4096 global block palette ids (index y<<8|z<<4|x); biomes: 64 global biome ids (y<<4|z<<2|x). */
		public void section(int y, int[] blocks, int[] biomes) {
			ByteArrayOutputStream s = new ByteArrayOutputStream();
			s.write(y);
			int[] local = palette(s, blocks);
			if (local != null) {
				for (int i = 0; i < 4096; ) {
					int j = i;
					while (j < 4096 && blocks[j] == blocks[i]) j++;
					varint(s, j - i);
					varint(s, local[i]);
					i = j;
				}
			}
			int[] bl = palette(s, biomes);
			if (bl != null) for (int i = 0; i < 64; i++) s.write(bl[i]);
			sections.add(s.toByteArray());
		}

		/** Writes the palette; returns each entry's local index, or null when there is one value. */
		private static int[] palette(ByteArrayOutputStream s, int[] ids) {
			Map<Integer, Integer> seen = new LinkedHashMap<>();
			for (int id : ids) seen.putIfAbsent(id, seen.size());
			varint(s, seen.size());
			for (int id : seen.keySet()) varint(s, id);
			if (seen.size() == 1) return null;
			int[] local = new int[ids.length];
			for (int i = 0; i < ids.length; i++) local[i] = seen.get(ids[i]);
			return local;
		}

		public byte[] bytes() {
			out.reset();
			varint(out, sections.size());
			for (byte[] b : sections) out.writeBytes(b);
			return out.toByteArray();
		}
	}

	public interface SectionVisitor {
		void section(int y, int[] blocks, int[] biomes);
	}

	/** Reads a chunk body: blocks and biomes as global palette ids (the arrays are reused between sections). */
	public static void readChunk(byte[] body, SectionVisitor visitor) {
		int[] pos = {0};
		int[] blocks = new int[4096], biomes = new int[64];
		int count = varint(body, pos);
		for (int s = 0; s < count; s++) {
			int y = body[pos[0]++];
			int[] pal = readPalette(body, pos);
			if (pal.length == 1) java.util.Arrays.fill(blocks, pal[0]);
			else {
				for (int i = 0; i < 4096; ) {
					int run = varint(body, pos), v = pal[varint(body, pos)];
					java.util.Arrays.fill(blocks, i, i + run, v);
					i += run;
				}
			}
			int[] bp = readPalette(body, pos);
			if (bp.length == 1) java.util.Arrays.fill(biomes, bp[0]);
			else for (int i = 0; i < 64; i++) biomes[i] = bp[body[pos[0]++]];
			visitor.section(y, blocks, biomes);
		}
	}

	private static int[] readPalette(byte[] b, int[] pos) {
		int[] p = new int[varint(b, pos)];
		for (int i = 0; i < p.length; i++) p[i] = varint(b, pos);
		return p;
	}

	static void varint(ByteArrayOutputStream out, int v) {
		while ((v & ~0x7F) != 0) {
			out.write((v & 0x7F) | 0x80);
			v >>>= 7;
		}
		out.write(v);
	}

	static int varint(byte[] b, int[] pos) {
		int v = 0, shift = 0;
		for (;;) {
			int x = b[pos[0]++] & 0xFF;
			v |= (x & 0x7F) << shift;
			if ((x & 0x80) == 0) return v;
			shift += 7;
		}
	}

	// ------------------------------------------------------------------ digests

	/** The chunk's digest: its body and its block entities' canonical JSON, sorted. */
	public static long hash(byte[] body, List<JsonObject> blockEntities) {
		long h = 0xcbf29ce484222325L;
		for (byte x : body) h = (h ^ (x & 0xFF)) * 0x100000001b3L;
		List<String> bes = new ArrayList<>();
		if (blockEntities != null) for (JsonObject o : blockEntities) bes.add(GSON.toJson(canonical(o)));
		bes.sort(null);
		for (String s : bes) {
			for (byte x : s.getBytes(StandardCharsets.UTF_8)) h = (h ^ (x & 0xFF)) * 0x100000001b3L;
			h = (h ^ 10) * 0x100000001b3L;
		}
		return h;
	}

	/** The same JSON with every object's keys sorted, so equal data always prints the same. */
	public static JsonElement canonical(JsonElement e) {
		if (e.isJsonObject()) {
			TreeMap<String, JsonElement> sorted = new TreeMap<>();
			for (var en : e.getAsJsonObject().entrySet()) sorted.put(en.getKey(), canonical(en.getValue()));
			JsonObject o = new JsonObject();
			sorted.forEach(o::add);
			return o;
		}
		if (e.isJsonArray()) {
			JsonArray a = new JsonArray();
			for (JsonElement x : e.getAsJsonArray()) a.add(canonical(x));
			return a;
		}
		return e;
	}
}
