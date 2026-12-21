// Profile settings (the Settings button on a profile): what is stored, what the game starts with, the hooks.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { EventEmitter } = require('events');
const { sandbox } = require('./helpers');

const ps = require('../src/main/profile-settings');

test('settings are off until switched on, and null switches one off again', () => {
  let s = ps.apply(null, {});
  assert.deepEqual(s, ps.EMPTY);
  s = ps.apply(s, { window: { fullscreen: 1, width: '1280', height: 720 }, memoryMb: 6000, gcPreset: 'lowlatency' });
  assert.deepEqual(s.window, { fullscreen: true, width: 1280, height: 720 });
  assert.equal(s.memoryMb, 6000);
  assert.equal(s.gcPreset, 'lowlatency');
  s = ps.apply(s, { window: null });
  assert.equal(s.window, null);
  assert.equal(s.memoryMb, 6000, 'other settings stay');
  assert.equal(ps.apply(s, { memoryMb: 10 }).memoryMb, 1024, 'memory is kept to at least 1 GB');
  assert.equal(ps.apply(s, { gcPreset: 'nonsense' }).gcPreset, 'optimized');
  assert.equal(ps.apply(s, { madeUp: 1 }).madeUp, undefined, 'unknown keys are ignored');
});

test('bad values are refused in plain words and change nothing', () => {
  assert.throws(() => ps.apply(null, { window: { width: 10, height: 480 } }), /Width must be between/);
  assert.throws(() => ps.apply(null, { javaArgs: '-Xss4M oops' }), /must each start with "-"/);
  assert.throws(() => ps.apply(null, { env: 'NOEQUALS' }), /KEY=value/);
  assert.throws(() => ps.apply(null, { env: '1BAD=x' }), /can't be an environment variable name/);
  assert.throws(() => ps.apply(null, { javaPath: '   ' }), /Pick the Java/);
});

test('environment variables, Java arguments, Java path and hooks are cleaned', () => {
  const s = ps.apply(null, {
    env: 'A=1\n  B=two=2  \n\n',
    javaArgs: '  -Xss4M    -XX:+AlwaysPreTouch ',
    javaPath: '"C:\\Java\\bin\\javaw.exe"',
    hooks: { pre: ' echo hi ', wrapper: '', post: null },
  });
  assert.deepEqual(s.env, { A: '1', B: 'two=2' });
  assert.equal(s.javaArgs, '-Xss4M -XX:+AlwaysPreTouch');
  assert.equal(s.javaPath, 'C:\\Java\\bin\\javaw.exe');
  assert.deepEqual(s.hooks, { pre: 'echo hi', wrapper: '', post: '' });
});

test("the profile's settings win over Settings, the rest comes from Settings", () => {
  const global = { memoryMb: 4096, javaPath: '', gcPreset: 'optimized', jvmArgs: '-Xss2M', username: 'P' };
  assert.deepEqual(
    { ...ps.effective(global, {}) },
    { ...global, env: {}, window: null, hooks: null }
  );
  const own = ps.apply(null, { memoryMb: 8192, javaArgs: '', env: 'X=1', javaPath: 'j.exe' });
  const e = ps.effective(global, { settings: own });
  assert.equal(e.memoryMb, 8192);
  assert.equal(e.jvmArgs, '', 'custom Java arguments replace the ones from Settings, even empty');
  assert.equal(e.javaPath, 'j.exe');
  assert.equal(e.gcPreset, 'optimized');
  assert.deepEqual(e.env, { X: '1' });
  assert.equal(e.username, 'P');
});

test('window arguments and the wrapper command', () => {
  assert.deepEqual(ps.windowArgs(null), []);
  assert.deepEqual(ps.windowArgs({ width: 1280, height: 720, fullscreen: false }), ['--width', '1280', '--height', '720']);
  assert.deepEqual(ps.windowArgs({ width: 1280, height: 720, fullscreen: true }).slice(-1), ['--fullscreen']);
  assert.deepEqual(ps.command(null, 'java', ['-cp', 'x']), { file: 'java', args: ['-cp', 'x'] });
  assert.deepEqual(ps.command({ wrapper: '"C:\\Tools\\my wrap.exe" --flag' }, 'java', ['-cp']), { file: 'C:\\Tools\\my wrap.exe', args: ['--flag', 'java', '-cp'] });
});

test('a hook runs in the profile folder with the INST_ variables and reports its exit code', async () => {
  const box = sandbox();
  try {
    const out = path.join(box.root, 'out.txt');
    const env = ps.hookEnv({ name: 'My Pack', id: 'my-pack-abc' }, box.root, 'java.exe');
    const script = "require('fs').writeFileSync('out.txt', process.cwd() + '|' + process.env.INST_NAME); process.exit(3)";
    const code = await ps.runHook(`"${process.execPath}" -e "${script}"`, { cwd: box.root, env });
    assert.equal(code, 3);
    const [cwd, name] = fs.readFileSync(out, 'utf8').split('|');
    assert.equal(fs.realpathSync(cwd), fs.realpathSync(box.root));
    assert.equal(name, 'My Pack');
    const lines = [];
    assert.equal(await ps.runHook(`"${process.execPath}" -e "console.log('hello')"`, { cwd: box.root, env, log: (l) => lines.push(l) }), 0);
    assert.deepEqual(lines, ['hello']);
  } finally {
    box.cleanup();
  }
});

test('Test Java reads the version Java prints, and refuses what is not Java', async () => {
  const fake = (text, code) => () => {
    const child = new EventEmitter();
    child.stdout = new EventEmitter();
    child.stderr = new EventEmitter();
    child.kill = () => {};
    setImmediate(() => {
      child.stderr.emit('data', text);
      child.emit('exit', code);
    });
    return child;
  };
  assert.equal(await ps.testJava('java', fake('openjdk version "21.0.5" 2024-10-15\nOpenJDK 64-Bit Server VM', 0)), 'Java 21.0.5 (64-bit)');
  await assert.rejects(ps.testJava('notepad', fake('hello', 0)), /didn't answer like Java/);
});

test('instances keep their settings, copy themselves and take a picture', async () => {
  const box = sandbox();
  try {
    const instances = box.load('instances');
    const inst = instances.create({ name: 'Pack', mcVersion: '26.3', loader: 'fabric' });
    instances.saveSettings(inst.id, { memoryMb: 6144, window: { width: 1600, height: 900 } });
    assert.equal(instances.get(inst.id).settings.memoryMb, 6144);
    assert.throws(() => instances.saveSettings(inst.id, { javaArgs: 'bad' }));
    assert.equal(instances.get(inst.id).settings.memoryMb, 6144, 'a refused change leaves the settings as they were');

    const dir = instances.dir(inst.id);
    fs.mkdirSync(path.join(dir, 'saves', 'World'), { recursive: true });
    fs.writeFileSync(path.join(dir, 'saves', 'World', 'level.dat'), 'x');
    fs.mkdirSync(path.join(dir, 'logs'));
    fs.writeFileSync(path.join(dir, 'logs', 'latest.log'), 'old');
    instances.set(inst.id, { stellar: true, launches: 5, playMs: 1000 });

    const copy = await instances.duplicate(inst.id);
    assert.notEqual(copy.id, inst.id);
    assert.equal(copy.name, 'Pack (copy)');
    assert.equal(copy.stellar, false, 'there is one Stellar profile');
    assert.equal(copy.addStellar, true);
    assert.equal(copy.launches, 0);
    assert.equal(copy.settings.memoryMb, 6144, 'settings come along');
    const copyDir = instances.dir(copy.id);
    assert.ok(fs.existsSync(path.join(copyDir, 'saves', 'World', 'level.dat')), 'worlds come along');
    assert.ok(!fs.existsSync(path.join(copyDir, 'logs')), 'logs stay with the original');
    assert.equal(instances.get(copy.id).id, copy.id);

    const png = 'data:image/png;base64,iVBORw0KGgo=';
    assert.equal(instances.setIcon(inst.id, png).icon, png);
    assert.equal(instances.setIcon(inst.id, null).icon, null);
    assert.throws(() => instances.setIcon(inst.id, 'javascript:alert(1)'), /can't be used/);
  } finally {
    box.cleanup();
  }
});

test('Detect finds the Javas under the usual folders, each once, newest first', async () => {
  const box = sandbox();
  try {
    const exe = process.platform === 'win32' ? 'javaw.exe' : 'java';
    const make = (...parts) => {
      const p = path.join(box.root, ...parts, 'bin', exe);
      fs.mkdirSync(path.dirname(p), { recursive: true });
      fs.writeFileSync(p, '');
      return p;
    };
    const a = make('runtimes', 'java-runtime-delta', 'windows-x64', 'java-runtime-delta');
    const b = make('modrinth', 'zulu17');
    fs.mkdirSync(path.join(box.root, 'empty', 'nothing'), { recursive: true });
    const places = [path.join(box.root, 'runtimes'), path.join(box.root, 'modrinth'), path.join(box.root, 'modrinth'), path.join(box.root, 'empty'), path.join(box.root, 'missing')];
    assert.deepEqual(ps.findJavas(places).sort(), [a, b].sort());
    const found = await ps.detectJavas({ places, test: async (p) => (p === a ? 'Java 21.0.7 (64-bit)' : p === b ? 'Java 17.0.2' : 'x') });
    assert.deepEqual(found.map((j) => j.version), ['Java 21.0.7 (64-bit)', 'Java 17.0.2']);
    const broken = await ps.detectJavas({ places, test: async () => { throw new Error('no'); } });
    assert.deepEqual(broken, [], "Javas that don't run are left out");
  } finally {
    box.cleanup();
  }
});
