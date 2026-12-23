// The Java flags a game starts with: memory, garbage collector preset, and the player's own arguments on top.
// The player's arguments always win. Java takes the last of two equal flags but refuses to start with two
// garbage collectors, so whatever the player sets is taken out of ours instead of only being put after it.
const { rulesAllow } = require('./rules');

const PRESETS = ['optimized', 'lowlatency', 'mojang', 'default'];

const COLLECTOR = /^-XX:\+Use(?:G1|Z|Shenandoah|Serial|Parallel|ParallelOld|ConcMarkSweep|ParNew|Epsilon)GC$/;
/** Flags that only tune one collector: useless (or refused) with another one. */
const TUNING = /^-XX:(?:G1\w*=|[+-](?:G1|ZGenerational$)|MaxGCPauseMillis=|[+-]ParallelRefProcEnabled$)/;
/** Two flags that belong together on Java 8, not two collectors. */
const PAIRS = [['-XX:+UseConcMarkSweepGC', '-XX:+UseParNewGC'], ['-XX:+UseParallelGC', '-XX:+UseParallelOldGC']];

const SETS_MAX = /^(?:-Xmx|-XX:(?:MaxHeapSize|MaxRAMPercentage|MaxRAMFraction|MaxRAM|ErgoHeapSizeLimit)=)/;
const SETS_MIN = /^(?:-Xms|-XX:(?:InitialHeapSize|MinHeapSize|InitialRAMPercentage|InitialRAMFraction)=)/;

/** What Minecraft's own launcher used for every version before its files carried their own list (26.1). */
const MOJANG_OLD = [
  '-XX:+UnlockExperimentalVMOptions',
  '-XX:+UseG1GC',
  '-XX:G1NewSizePercent=20',
  '-XX:G1ReservePercent=20',
  '-XX:MaxGCPauseMillis=50',
  '-XX:G1HeapRegionSize=32M',
];

const splitArgs = (text) => String(text || '').split(/\s+/).filter(Boolean);

/** Megabytes in the last -Xmx/-Xms style argument matching re ("-Xmx6G" -> 6144), or null. */
function sizeMb(args, re) {
  const last = args.filter((a) => re.test(a)).pop();
  const m = last && /^(\d+)([kmgt]?)$/i.exec(last.replace(re, ''));
  if (!m) return null;
  return (Number(m[1]) * { '': 1, k: 1024, m: 1024 ** 2, g: 1024 ** 3, t: 1024 ** 4 }[m[2].toLowerCase()]) / 1024 ** 2;
}
const maxMb = (args) => sizeMb(args, /^(?:-Xmx|-XX:MaxHeapSize=)/);
const minMb = (args) => sizeMb(args, /^(?:-Xms|-XX:InitialHeapSize=)/);

const START_MB = 512;

/** -Xmx and -Xms from the memory setting, without the ones the player set. */
function heapArgs(memoryMb, own = []) {
  const out = [];
  // Java refuses to start when the start size is above the maximum, so ours gives way to the player's.
  if (!own.some((a) => SETS_MAX.test(a))) out.push(`-Xmx${Math.max(memoryMb, Math.ceil(minMb(own) || 0))}M`);
  if (!own.some((a) => SETS_MIN.test(a)) && (maxMb(own) ?? START_MB) >= START_MB) out.push(`-Xms${START_MB}M`);
  return out;
}

/** A list with one garbage collector: the first (or with last: true the last) of them stays. */
function oneCollector(args, { last = false } = {}) {
  const found = [...new Set(args.filter((a) => COLLECTOR.test(a)))];
  if (found.length < 2 || PAIRS.some((pair) => found.every((a) => pair.includes(a)))) return args;
  const keep = last ? args.filter((a) => COLLECTOR.test(a)).pop() : found[0];
  return args.filter((a) => !COLLECTOR.test(a) || a === keep);
}

/**
 * Mojang's own flags for this version (the "default-user-jvm" list in its version file) without their memory
 * sizes: the launcher's memory setting stays. sys: the system the rules are checked for (tests).
 */
function mojangFlags(block, sys) {
  if (!Array.isArray(block)) return MOJANG_OLD;
  const flags = [];
  for (const item of block) {
    if (typeof item === 'string') flags.push(item);
    else if (item && rulesAllow(item.rules, {}, sys)) flags.push(...[item.value].flat().filter((v) => typeof v === 'string'));
  }
  return oneCollector(flags.filter((f) => !SETS_MAX.test(f) && !SETS_MIN.test(f)));
}

/**
 * Garbage collector flags. "optimized" tunes G1 for short pauses (fewer stutters in fights);
 * "lowlatency" uses ZGC on Java 17+; "mojang" is what Minecraft's own launcher uses; "default" leaves Java alone.
 */
function performanceFlags(preset, javaMajor, mojangBlock, sys) {
  const g1 = [
    '-XX:+UseG1GC',
    '-XX:+UnlockExperimentalVMOptions',
    '-XX:G1NewSizePercent=20',
    '-XX:G1ReservePercent=20',
    '-XX:MaxGCPauseMillis=50',
    '-XX:G1HeapRegionSize=32M',
    '-XX:+ParallelRefProcEnabled',
    '-XX:+DisableExplicitGC',
  ];
  if (preset === 'default') return [];
  if (preset === 'mojang') return mojangFlags(mojangBlock, sys);
  if (preset === 'lowlatency' && javaMajor >= 17) {
    // Java 21 and 22 run the older ZGC unless the generational one is asked for. From 23 on it's the only one
    // or the default, and asking for it is a warning that turns into an error in later versions.
    const generational = javaMajor === 21 || javaMajor === 22 ? ['-XX:+ZGenerational'] : [];
    return ['-XX:+UseZGC', ...generational, '-XX:+DisableExplicitGC', '-XX:+AlwaysPreTouch'];
  }
  return g1;
}

/** The preset's flags that still make sense next to the player's own arguments. */
function besideOwn(flags, own) {
  const theirs = own.filter((a) => COLLECTOR.test(a));
  if (!theirs.length) return flags;
  const same = flags.some((f) => theirs.includes(f));
  return flags.filter((f) => !COLLECTOR.test(f) && (same || !TUNING.test(f)));
}

/**
 * Everything the launcher itself puts in front (memory and preset), and the player's arguments, which go last,
 * right before the main class.
 */
function javaFlags({ memoryMb, preset = 'optimized', javaMajor = 8, own = [], mojangBlock, sys }) {
  const mine = oneCollector(own, { last: true });
  return { launcher: [...heapArgs(memoryMb, mine), ...besideOwn(performanceFlags(preset, javaMajor, mojangBlock, sys), mine)], own: mine };
}

/** The player's arguments without their memory sizes (the crash fix "Give it 6144 MB" replaces them). */
const withoutHeap = (text) => splitArgs(text).filter((a) => !SETS_MAX.test(a) && !SETS_MIN.test(a)).join(' ');

module.exports = { PRESETS, COLLECTOR, splitArgs, maxMb, heapArgs, performanceFlags, mojangFlags, javaFlags, withoutHeap };
