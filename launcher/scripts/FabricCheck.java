// Ground truth for the mod check: asks Fabric Loader's own classes, without starting Minecraft.
// Used by test-modcheck-popular.js. Run with a JDK and the fabric-loader jar on the class path:
//   java -cp fabric-loader-0.20.1.jar FabricCheck.java meta <jar list file>
//   java -cp fabric-loader-0.20.1.jar FabricCheck.java pred <pairs file>
//   java -cp fabric-loader-0.20.1.jar FabricCheck.java resolve <cases file> <loader jar>
//
// meta:    every fabric.mod.json in the listed jars (and the jars nested in them) through ModMetadataParser.
//          One JSON object per line: {"jar","chain","id","version","semantic","env","provides","depends","breaks"}
//          or {"jar","chain","error"}.
// pred:    lines "P<TAB>predicate<TAB>version" -> 1 / 0 / E (predicate invalid) / V (version invalid),
//          lines "C<TAB>a<TAB>b" -> -1 / 0 / 1 / V. One answer per line, in order.
// resolve: blocks "CASE<TAB>name<TAB>minecraft<TAB>java" then jar paths, then "END". Runs ModDiscoverer and
//          ModResolver like FabricLoaderImpl.setup() does. Prints "RESULT<TAB>name<TAB>OK<TAB>id@version ..."
//          or "RESULT<TAB>name<TAB>FAIL<TAB>message" (newlines as \n).
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.fabricmc.loader.impl.discovery.ArgumentModCandidateFinder;
import net.fabricmc.loader.impl.discovery.ModCandidateImpl;
import net.fabricmc.loader.impl.discovery.ModDiscoverer;
import net.fabricmc.loader.impl.discovery.ModResolver;
import net.fabricmc.loader.impl.game.GameProvider;
import net.fabricmc.loader.impl.launch.FabricLauncher;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.fabricmc.loader.impl.metadata.BuiltinModMetadata;
import net.fabricmc.loader.impl.metadata.DependencyOverrides;
import net.fabricmc.loader.impl.metadata.LoaderModMetadata;
import net.fabricmc.loader.impl.metadata.ModMetadataParser;
import net.fabricmc.loader.impl.metadata.NestedJarEntry;
import net.fabricmc.loader.impl.metadata.VersionOverrides;
import net.fabricmc.loader.impl.util.Arguments;

public class FabricCheck {
  static PrintStream out;

  public static void main(String[] args) throws Exception {
    out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
    switch (args[0]) {
      case "meta" -> meta(Path.of(args[1]));
      case "pred" -> pred(Path.of(args[1]));
      case "resolve" -> resolve(Path.of(args[1]), Path.of(args[2]));
      default -> throw new IllegalArgumentException(args[0]);
    }
  }

  // ---------------------------------------------------------------------------------------------- meta

  static Path configDir;

  static void meta(Path list) throws Exception {
    configDir = Files.createTempDirectory("fabriccheck-config");
    for (String line : Files.readAllLines(list, StandardCharsets.UTF_8)) {
      if (line.isBlank()) continue;
      byte[] data = Files.readAllBytes(Path.of(line));
      readJar(line, data, new ArrayList<>(), Path.of(line));
    }
  }

  static Map<String, byte[]> entries(byte[] data) throws IOException {
    Map<String, byte[]> map = new HashMap<>();
    try (ZipInputStream zin = new ZipInputStream(new ByteArrayInputStream(data))) {
      ZipEntry e;
      while ((e = zin.getNextEntry()) != null) {
        if (e.isDirectory()) continue;
        map.putIfAbsent(e.getName(), zin.readAllBytes());
      }
    }
    return map;
  }

  // A jar in mods/ is opened with ZipFile (as Fabric's ModDiscoverer does: the last of two same-named entries
  // wins), a nested one is read as a stream (the first wins).
  static Map<String, byte[]> fileEntries(Path path) throws IOException {
    Map<String, byte[]> map = new HashMap<>();
    try (ZipFile zf = new ZipFile(path.toFile())) {
      Enumeration<? extends ZipEntry> en = zf.entries();
      while (en.hasMoreElements()) {
        ZipEntry e = en.nextElement();
        if (e.isDirectory() || map.containsKey(e.getName())) continue;
        ZipEntry pick = zf.getEntry(e.getName());
        try (InputStream in = zf.getInputStream(pick)) {
          map.put(e.getName(), in.readAllBytes());
        }
      }
    }
    return map;
  }

  static void readJar(String jar, byte[] data, List<String> chain, Path top) {
    Map<String, byte[]> files;
    try {
      files = top != null ? fileEntries(top) : entries(data);
    } catch (Exception e) {
      out.println(obj("jar", jar, "chain", chain, "error", "zip: " + e));
      return;
    }
    byte[] fmj = files.get("fabric.mod.json");
    if (fmj == null) return;
    LoaderModMetadata m;
    try {
      m = ModMetadataParser.parseMetadata(new ByteArrayInputStream(fmj), jar + chain, chain, new VersionOverrides(), new DependencyOverrides(configDir), false);
    } catch (Throwable e) {
      StringBuilder msg = new StringBuilder();
      for (Throwable t = e; t != null; t = t.getCause()) msg.append(msg.length() > 0 ? " <- " : "").append(t.getClass().getSimpleName()).append(": ").append(t.getMessage());
      out.println(obj("jar", jar, "chain", chain, "error", msg.toString()));
      return;
    }
    Map<String, Object> depends = new LinkedHashMap<>();
    Map<String, Object> breaks = new LinkedHashMap<>();
    for (ModDependency d : m.getDependencies()) {
      Map<String, Object> target = d.getKind() == ModDependency.Kind.DEPENDS ? depends : d.getKind() == ModDependency.Kind.BREAKS ? breaks : null;
      if (target == null) continue;
      target.put(d.getModId(), matcherStrings(d));
    }
    String env = m.getEnvironment().name();
    out.println(obj("jar", jar, "chain", chain, "id", m.getId(), "version", m.getVersion().getFriendlyString(), "semantic", m.getVersion() instanceof SemanticVersion, "env", env,
        "provides", new ArrayList<>(m.getProvides()), "depends", depends, "breaks", breaks, "schema", m.getSchemaVersion()));
    for (NestedJarEntry n : m.getJars()) {
      byte[] inner = files.get(n.getFile());
      if (inner == null) continue;
      List<String> next = new ArrayList<>(chain);
      next.add(n.getFile());
      readJar(jar, inner, next, null);
    }
  }

  @SuppressWarnings("unchecked")
  static List<String> matcherStrings(ModDependency d) {
    try {
      Field f = d.getClass().getDeclaredField("matcherStringList");
      f.setAccessible(true);
      return (List<String>) f.get(d);
    } catch (Exception e) {
      List<String> list = new ArrayList<>();
      for (VersionPredicate p : d.getVersionRequirements()) list.add(p.toString());
      return list;
    }
  }

  // ---------------------------------------------------------------------------------------------- pred

  static void pred(Path file) throws Exception {
    StringBuilder sb = new StringBuilder();
    Map<String, Object> preds = new HashMap<>();
    Map<String, Object> versions = new HashMap<>();
    for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
      String[] p = line.split("\t", -1);
      if (p[0].equals("P")) {
        Object pred = preds.computeIfAbsent(p[1], s -> {
          try {
            return VersionPredicate.parse(s);
          } catch (Exception e) {
            return e;
          }
        });
        Object v = versions.computeIfAbsent(p[2], FabricCheck::version);
        if (pred instanceof Exception) sb.append('E');
        else if (v instanceof Exception) sb.append('V');
        else sb.append(((VersionPredicate) pred).test((Version) v) ? '1' : '0');
      } else if (p[0].equals("C")) {
        Object a = versions.computeIfAbsent(p[1], FabricCheck::version);
        Object b = versions.computeIfAbsent(p[2], FabricCheck::version);
        if (a instanceof Exception || b instanceof Exception) sb.append('V');
        else sb.append(Integer.signum(((Version) a).compareTo((Version) b)));
      }
      sb.append('\n');
    }
    out.print(sb);
  }

  static Object version(String s) {
    try {
      return Version.parse(s);
    } catch (Exception e) {
      return e;
    }
  }

  // ---------------------------------------------------------------------------------------------- resolve

  static void resolve(Path file, Path loaderJar) throws Exception {
    Path tmp = Files.createTempDirectory("fabriccheck");
    String[] mc = { "26.3" };
    Arguments arguments = new Arguments();
    FabricLauncher launcher = (FabricLauncher) Proxy.newProxyInstance(FabricCheck.class.getClassLoader(), new Class<?>[] { FabricLauncher.class }, (proxy, method, a) -> switch (method.getName()) {
      case "getEnvironmentType" -> EnvType.CLIENT;
      case "isDevelopment" -> false;
      case "getClassPath" -> List.of();
      case "hashCode" -> 1;
      case "equals" -> proxy == a[0];
      case "toString" -> "FabricCheckLauncher";
      default -> null;
    });
    FabricLauncherBase.setLauncher(launcher);
    GameProvider provider = (GameProvider) Proxy.newProxyInstance(FabricCheck.class.getClassLoader(), new Class<?>[] { GameProvider.class }, (proxy, method, a) -> switch (method.getName()) {
      case "getGameId" -> "minecraft";
      case "getGameName" -> "Minecraft";
      case "getRawGameVersion", "getNormalizedGameVersion" -> mc[0];
      case "getBuiltinMods" -> List.of(new GameProvider.BuiltinMod(List.of(tmp), new BuiltinModMetadata.Builder("minecraft", mc[0]).setName("Minecraft").build()));
      case "getLaunchDirectory" -> tmp;
      case "getArguments" -> arguments;
      case "isEnabled", "requiresUrlClassLoader", "canOpenErrorGui", "hasAwtSupport" -> false;
      case "hashCode" -> 2;
      case "equals" -> proxy == a[0];
      case "toString" -> "FabricCheckProvider";
      default -> null;
    });
    FabricLoaderImpl.INSTANCE.setGameProvider(provider);

    List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
    for (int i = 0; i < lines.size(); i++) {
      String[] head = lines.get(i).split("\t");
      if (!head[0].equals("CASE")) continue;
      String name = head[1];
      mc[0] = head[2];
      System.setProperty("java.specification.version", head[3]);
      List<String> jars = new ArrayList<>();
      jars.add(loaderJar.toString()); // what ClasspathModCandidateFinder finds in a real launch
      while (!lines.get(++i).equals("END")) jars.add(lines.get(i));
      Path listFile = tmp.resolve("mods.txt");
      Files.write(listFile, jars, StandardCharsets.UTF_8);
      System.setProperty("fabric.addMods", "@" + listFile);
      try {
        ModDiscoverer discoverer = new ModDiscoverer(new VersionOverrides(), new DependencyOverrides(tmp));
        discoverer.addCandidateFinder(new ArgumentModCandidateFinder(false));
        Map<String, Set<ModCandidateImpl>> envDisabled = new HashMap<>();
        List<ModCandidateImpl> candidates = discoverer.discoverMods(FabricLoaderImpl.INSTANCE, envDisabled);
        List<ModCandidateImpl> mods = ModResolver.resolve(candidates, EnvType.CLIENT, envDisabled);
        StringBuilder sb = new StringBuilder();
        mods.stream().map(m -> m.getId() + "@" + m.getVersion().getFriendlyString()).sorted().forEach(s -> sb.append(s).append(' '));
        out.println("RESULT\t" + name + "\tOK\t" + sb.toString().trim());
      } catch (Throwable e) {
        String msg = String.valueOf(e.getMessage() == null ? e : e.getMessage());
        out.println("RESULT\t" + name + "\tFAIL\t" + msg.replace("\r", "").replace("\n", "\\n"));
      }
    }
  }

  // ---------------------------------------------------------------------------------------------- JSON out

  static String obj(Object... kv) {
    StringBuilder sb = new StringBuilder("{");
    for (int i = 0; i < kv.length; i += 2) {
      if (i > 0) sb.append(',');
      sb.append(json(kv[i])).append(':').append(json(kv[i + 1]));
    }
    return sb.append('}').toString();
  }

  static String json(Object o) {
    if (o == null) return "null";
    if (o instanceof Boolean || o instanceof Number) return o.toString();
    if (o instanceof Map<?, ?> m) {
      StringBuilder sb = new StringBuilder("{");
      boolean first = true;
      for (Map.Entry<?, ?> e : m.entrySet()) {
        if (!first) sb.append(',');
        first = false;
        sb.append(json(String.valueOf(e.getKey()))).append(':').append(json(e.getValue()));
      }
      return sb.append('}').toString();
    }
    if (o instanceof Collection<?> c) {
      StringBuilder sb = new StringBuilder("[");
      boolean first = true;
      for (Object x : c) {
        if (!first) sb.append(',');
        first = false;
        sb.append(json(x));
      }
      return sb.append(']').toString();
    }
    String s = o.toString();
    StringBuilder sb = new StringBuilder("\"");
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '"' -> sb.append("\\\"");
        case '\\' -> sb.append("\\\\");
        default -> {
          if (c < 0x20 || c == 0x2028 || c == 0x2029) sb.append(String.format("\\u%04x", (int) c));
          else sb.append(c);
        }
      }
    }
    return sb.append('"').toString();
  }
}
