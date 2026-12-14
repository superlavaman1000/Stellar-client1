package dev.stellarclient.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigStoreTest {
	@TempDir
	Path dir;

	private StellarConfig sample() {
		StellarConfig cfg = new StellarConfig();
		ModuleConfig m = new ModuleConfig();
		m.enabled = true;
		m.favorite = true;
		m.settings.put("display", "percent");
		m.layout = new WidgetLayout(Anchor.BOTTOM_CENTER, 120, 2);
		m.layout.scale = 1.5f;
		m.layout.locked = true;
		cfg.modules.put("armor", m);
		return cfg;
	}

	@Test
	void missingFileGivesDefaults() {
		StellarConfig cfg = new ConfigStore(dir.resolve("client.json"), s -> { }).load();
		assertTrue(cfg.modules.isEmpty());
	}

	@Test
	void saveThenLoadRoundTrips() throws Exception {
		Path file = dir.resolve("nested/client.json");
		try (ConfigStore store = new ConfigStore(file, s -> { })) {
			store.saveAsync(sample()).get();
		}
		StellarConfig back = new ConfigStore(file, s -> { }).load();
		ModuleConfig m = back.modules.get("armor");
		assertTrue(m.enabled && m.favorite);
		assertEquals("percent", m.settings.get("display"));
		assertEquals(sample().modules.get("armor").layout, m.layout);
		assertFalse(Files.exists(file.resolveSibling("client.json.tmp")), "temp file left behind");
	}

	@Test
	void corruptFileIsSetAsideAndDefaultsLoad() throws Exception {
		Path file = dir.resolve("client.json");
		Files.writeString(file, "{ this is not json");
		List<String> logs = new ArrayList<>();
		StellarConfig cfg = new ConfigStore(file, logs::add).load();
		assertTrue(cfg.modules.isEmpty());
		assertFalse(Files.exists(file));
		try (Stream<Path> files = Files.list(dir)) {
			assertTrue(files.anyMatch(p -> p.getFileName().toString().startsWith("client.json.corrupt-")));
		}
		assertEquals(1, logs.size());
	}

	@Test
	void unknownModulesAndBadValuesSurviveLoad() throws Exception {
		Path file = dir.resolve("client.json");
		Files.writeString(file, """
			{"schemaVersion":1,"modules":{
			  "future_module":{"enabled":true,"settings":{"x":"1"}},
			  "fps":{"enabled":true,"layout":{"anchor":"NOT_AN_ANCHOR","x":5,"scale":99}}
			}}""");
		StellarConfig cfg = new ConfigStore(file, s -> { }).load();
		assertTrue(cfg.modules.containsKey("future_module"));
		WidgetLayout l = cfg.modules.get("fps").layout;
		assertEquals(Anchor.TOP_LEFT, l.anchor);
		assertEquals(WidgetLayout.MAX_SCALE, l.scale);
		assertEquals(5, l.x);
	}

	@Test
	void copyIsDeep() {
		StellarConfig a = sample();
		StellarConfig b = a.copy();
		b.modules.get("armor").layout.x = 999;
		b.modules.get("armor").settings.put("display", "durability");
		assertEquals(120, a.modules.get("armor").layout.x);
		assertEquals("percent", a.modules.get("armor").settings.get("display"));
	}
}
