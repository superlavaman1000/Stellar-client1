// Starting a game: the command line, the game outliving the launcher, and the log.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');
const { sandbox } = require('./helpers');
const { fakeLaunch } = require('./fixtures/fake-launch');

const wait = async (check, ms = 10000) => {
  for (const end = Date.now() + ms; Date.now() < end; ) {
    const value = check();
    if (value) return value;
    await new Promise((r) => setTimeout(r, 25));
  }
  throw new Error('Took too long');
};

const ACCOUNT = { name: 'P', uuid: 'u', accessToken: '0', type: 'msa' };
const INSTALL = { classpath: ['a.jar'], nativesDir: 'n', assetsRoot: 'a', gameAssets: 'a', assetIndexId: '1' };

test("the player's Java arguments come last and win over memory and preset", () => {
  const box = sandbox();
  try {
    const { buildArgs } = box.load('launch');
    const version = { id: 'v', mainClass: 'Main', javaVersion: { majorVersion: 25 }, arguments: { jvm: ['-cp', '${classpath}'], game: ['--x'] } };
    const plain = buildArgs(version, INSTALL, ACCOUNT, 'dir', 4096);
    assert.deepEqual(plain.slice(0, 2), ['-Xmx4096M', '-Xms512M']);
    assert.ok(plain.includes('-XX:+UseG1GC'), 'the default preset is unchanged');
    assert.deepEqual(plain.slice(-4), ['-cp', 'a.jar', 'Main', '--x']);

    const args = buildArgs(version, INSTALL, ACCOUNT, 'dir', 4096, 'optimized', { jvmArgs: '-Xmx6G -XX:MaxGCPauseMillis=100', logArgs: ['-Dlog=1'] });
    assert.deepEqual(args.filter((a) => a.startsWith('-Xmx')), ['-Xmx6G']);
    assert.equal(args.filter((a) => a.startsWith('-XX:MaxGCPauseMillis')).pop(), '-XX:MaxGCPauseMillis=100');
    assert.deepEqual(args.slice(args.indexOf('-Dlog=1')), ['-Dlog=1', '-Xmx6G', '-XX:MaxGCPauseMillis=100', 'Main', '--x']);

    // A custom Java's real version decides the flags, not the one Minecraft asks for.
    assert.ok(buildArgs(version, INSTALL, ACCOUNT, 'dir', 4096, 'lowlatency', { javaMajor: 21 }).includes('-XX:+ZGenerational'));
  } finally {
    box.cleanup();
  }
});

test("Mojang's flags are found for a Fabric profile too", () => {
  const box = sandbox();
  try {
    const { mojangBlock } = box.load('launch');
    const block = [{ value: ['-XX:+UseZGC'] }];
    const dir = path.join(box.root, 'versions', '26.3');
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(path.join(dir, '26.3.json'), JSON.stringify({ arguments: { 'default-user-jvm': block } }));
    assert.deepEqual(mojangBlock({ arguments: { jvm: [], game: [] } }, '26.3'), block, 'the merged version lacks it');
    assert.deepEqual(mojangBlock({ arguments: { 'default-user-jvm': block } }, 'x'), block);
    assert.equal(mojangBlock({}, '1.8.9'), null);
  } finally {
    box.cleanup();
  }
});

test('a launch passes the settings on, shows the output and notices a crash', async () => {
  const { box, id, launchModule, instances } = fakeLaunch(`
    console.log('ARGS ' + JSON.stringify(process.argv.slice(2)));
    console.log('<log4j:Event logger="a" timestamp="0" level="INFO" thread="main">');
    console.log('  <log4j:Message><![CDATA[Setting user: P]]></log4j:Message>');
    console.log('</log4j:Event>');
    setTimeout(() => process.exit(7), 400);
  `, { settings: { memoryMb: 2048, javaArgs: '-Xss2M', graphicsBackend: 'opengl' } });
  try {
    const lines = [];
    const states = [];
    await launchModule.launchInstance(id, { onProgress() {}, onLog: (l) => lines.push(l), onState: (s, m) => states.push([s, m]) });
    assert.deepEqual(launchModule.activeIds().running, [id]);
    assert.ok(id in JSON.parse(fs.readFileSync(path.join(box.root, 'running.json'), 'utf8')));
    await assert.rejects(launchModule.launchInstance(id, { onState() {} }), /already running/);

    await wait(() => states.length >= 3);
    assert.deepEqual(states.map(([s]) => s), ['installing', 'running', 'error']);
    assert.match(states[2][1], /exit code 7/);
    const args = JSON.parse(lines.find((l) => l.startsWith('ARGS ')).slice(5));
    assert.ok(args.includes('-Xmx2048M'));
    assert.equal(args[args.indexOf('game.Main') - 1], '-Xss2M');
    assert.ok(!args.includes('--graphicsBackend'), 'only for versions that know it');
    assert.ok(lines.some((l) => /^\[\d\d:\d\d:\d\d\] \[main\/INFO\]: Setting user: P$/.test(l)), 'XML output reads like a log');
    assert.deepEqual(launchModule.activeIds().running, []);
    assert.equal(instances.get(id).launches, 1);
    assert.deepEqual(JSON.parse(fs.readFileSync(path.join(box.root, 'running.json'), 'utf8')), {});
  } finally {
    box.cleanup();
  }
});

test('the game keeps running when the launcher is gone, and the next launcher finds it', async () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-launcher-test-'));
  const beat = path.join(dir, 'beat.txt');
  const { pid, root } = JSON.parse(execFileSync(process.execPath, [path.join(__dirname, 'fixtures', 'launch-and-leave.js'), beat], { encoding: 'utf8' }));
  try {
    const at = () => Number(fs.readFileSync(beat, 'utf8') || 0);
    const before = at();
    await wait(() => at() > before + 3);

    // The next launcher, on the same folder.
    const box = sandbox();
    box.cleanup();
    require.cache[require.resolve('electron')].exports.app.getPath = () => root;
    const launch = box.load('launch');
    const states = [];
    await launch.adoptRunning((id) => ({ onLog() {}, onProgress() {}, onState: (s) => states.push([id, s]) }));
    const [id] = launch.activeIds().running;
    assert.ok(id, 'the game counts as running');
    assert.deepEqual(states, [[id, 'running']]);
    await assert.rejects(launch.launchInstance(id, { onState() {} }), /already running/);
    launch.killInstance(id);
    await wait(() => states.length === 2);
    assert.equal(states[1][1], 'stopped');
    assert.deepEqual(launch.activeIds().running, []);
    assert.equal(box.load('instances').get(id).launches, 1, 'the play time counts');
  } finally {
    try {
      process.kill(pid);
    } catch {
      // ended already
    }
    // Windows holds on to the folder until the game's process is really gone; what is left in the temp folder is no failure.
    for (const folder of [dir, root]) {
      try {
        fs.rmSync(folder, { recursive: true, force: true, maxRetries: 10, retryDelay: 200 });
      } catch (e) {
        console.warn(`Left behind: ${folder} (${e.code})`);
      }
    }
  }
});

test('a number in running.json that belongs to another program now is forgotten', async () => {
  const box = sandbox();
  try {
    const running = box.load('running-games');
    const exe = path.basename(process.execPath);
    running.remember('a', { pid: process.pid, exe: 'something-else.exe', startedAt: Date.now() });
    running.remember('b', { pid: 2 ** 30, exe, startedAt: Date.now() });
    running.remember('c', { pid: process.pid, exe, startedAt: Date.now() });
    running.remember('d', { pid: process.pid, exe, startedAt: 1000 }); // before this PC started
    const found = (await running.leftOver()).map((g) => g.id);
    // Only Windows gets the check of the name.
    assert.deepEqual(found, process.platform === 'win32' ? ['c'] : ['a', 'c']);
    assert.ok(!('d' in JSON.parse(fs.readFileSync(path.join(box.root, 'running.json'), 'utf8'))));
  } finally {
    box.cleanup();
  }
});

test('a profile that can\'t be saved right after the start: the game is still read from, and its end noticed', async () => {
  const { box, id, launchModule, instances } = fakeLaunch(`
    // far more than a pipe holds: a game nobody reads from would stop here for good
    for (let i = 0; i < 4000; i++) console.log('line ' + i + ' '.repeat(100));
  `);
  const { update } = instances;
  let pid = null;
  try {
    const lines = [];
    const states = [];
    instances.update = () => {
      pid = JSON.parse(fs.readFileSync(path.join(box.root, 'running.json'), 'utf8'))[id].pid;
      throw Object.assign(new Error('EPERM: operation not permitted, rename'), { code: 'EPERM' });
    };
    await launchModule.launchInstance(id, { onProgress() {}, onLog: (l) => lines.push(l), onState: (s) => states.push(s) });
    await wait(() => states.length >= 3);
    assert.deepEqual(states, ['installing', 'running', 'stopped']);
    assert.ok(lines.some((l) => l.startsWith('line 3999')));
    assert.ok(lines.some((l) => /last played.*EPERM/.test(l)));
    assert.deepEqual(launchModule.activeIds(), { running: [], installing: [] });
  } finally {
    instances.update = update;
    try {
      process.kill(pid);
    } catch {
      // ended by itself, as it should
    }
    box.cleanup();
  }
});

test('a game started as "javaw" is found again as javaw.exe, and only that', { skip: process.platform !== 'win32' && 'only Windows adds .exe' }, async () => {
  const box = sandbox();
  try {
    const running = box.load('running-games');
    const exe = path.basename(process.execPath).replace(/\.exe$/i, '');
    running.remember('short', { pid: process.pid, exe, startedAt: Date.now() });
    running.remember('capitals', { pid: process.pid, exe: `${exe.toUpperCase()}.EXE`, startedAt: Date.now() });
    running.remember('other', { pid: process.pid, exe: exe.slice(1), startedAt: Date.now() });
    assert.deepEqual((await running.leftOver()).map((g) => g.id), ['short', 'capitals']);
  } finally {
    box.cleanup();
  }
});

test('running.json held by another program: the other games in it are not forgotten', () => {
  const box = sandbox();
  const { readFileSync } = fs;
  try {
    const running = box.load('running-games');
    running.remember('a', { pid: 1, exe: 'x', startedAt: 1 });
    running.remember('b', { pid: 2, exe: 'x', startedAt: 1 });
    const file = path.join(box.root, 'running.json');
    fs.readFileSync = (p, ...rest) => {
      if (p === file) throw Object.assign(new Error('EBUSY'), { code: 'EBUSY' });
      return readFileSync(p, ...rest);
    };
    running.remember('c', { pid: 3, exe: 'x', startedAt: 1 });
    const saved = JSON.parse(readFileSync(file, 'utf8'));
    assert.ok('a' in saved && 'b' in saved, Object.keys(saved).join());
  } finally {
    fs.readFileSync = readFileSync;
    box.cleanup();
  }
});
