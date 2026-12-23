// Crash help (diagnostics.js): fixes change the setting the game was really started with, and Vulkan failures.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const os = require('os');
const path = require('path');
const AdmZip = require('adm-zip');
const { sandbox } = require('./helpers');

const OOM = ['java.lang.OutOfMemoryError: Java heap space'];
const NO_ROOM = ['Error occurred during initialization of VM', 'Could not reserve enough space for 8388608KB object heap'];
const SMALL_PC = os.totalmem() < 6 * 1024 ** 3 && 'needs 6 GB of memory';

function setup(mcVersion = '26.4') {
  const box = sandbox();
  const instances = box.load('instances');
  const settings = box.load('settings');
  const diagnostics = box.load('diagnostics');
  const { id } = instances.create({ name: 'P', mcVersion, loader: 'vanilla' });
  settings.save({ memoryMb: 1024 });
  const analyze = (lines) => diagnostics.analyze(id, lines, Date.now());
  return { box, instances, settings, id, analyze, fix: (d) => diagnostics.applyFix(id, d.fix.action, {}) };
}

/** An installed game whose Main class holds this text. */
function clientJar(box, mcVersion, text) {
  const dir = path.join(box.root, 'versions', mcVersion);
  fs.mkdirSync(dir, { recursive: true });
  const zip = new AdmZip();
  zip.addFile('net/minecraft/client/main/Main.class', Buffer.from(text));
  zip.writeZip(path.join(dir, `${mcVersion}.jar`));
}

test("out of memory: the profile's own memory is what grows", { skip: SMALL_PC }, async () => {
  const s = setup();
  try {
    let d = s.analyze(OOM);
    assert.match(d.explanation, /1024 MB/);
    await s.fix(d);
    assert.equal(s.settings.get().memoryMb, 3072, 'no setting of its own: the launcher setting');

    s.instances.saveSettings(s.id, { memoryMb: 2048 });
    d = s.analyze(OOM);
    assert.match(d.explanation, /2048 MB/);
    assert.match(await s.fix(d), /This profile now gets 4096 MB/);
    assert.equal(s.instances.get(s.id).settings.memoryMb, 4096);
    assert.equal(s.settings.get().memoryMb, 3072, "other profiles' memory stays");
  } finally {
    s.box.cleanup();
  }
});

test('out of memory: a -Xmx among the Java arguments is what counted, and gives way to the fix', { skip: SMALL_PC }, async () => {
  const s = setup();
  try {
    s.settings.save({ jvmArgs: '-Xmx2G -Xss2M' });
    const d = s.analyze(OOM);
    assert.match(d.explanation, /2048 MB/);
    await s.fix(d);
    assert.equal(s.settings.get().memoryMb, 4096);
    assert.equal(s.settings.get().jvmArgs, '-Xss2M');
  } finally {
    s.box.cleanup();
  }
});

test('not enough room: always a smaller amount, named on the button', async () => {
  const s = setup();
  try {
    s.instances.saveSettings(s.id, { memoryMb: 8192 });
    assert.equal(s.analyze(NO_ROOM).fix.label, 'Lower memory to 4 GB');
    s.instances.saveSettings(s.id, { memoryMb: 3584 });
    const d = s.analyze(NO_ROOM);
    assert.equal(d.fix.label, 'Lower memory to 2560 MB');
    await s.fix(d);
    assert.equal(s.instances.get(s.id).settings.memoryMb, 2560);
    s.instances.saveSettings(s.id, { memoryMb: 1024 });
    assert.equal(s.analyze(NO_ROOM).fix, null);
  } finally {
    s.box.cleanup();
  }
});

test("wrong Java: the profile's own path goes first", async () => {
  const s = setup();
  try {
    const wrong = ['java.lang.UnsupportedClassVersionError: x'];
    assert.equal(s.analyze(wrong).fix, null);
    s.settings.save({ javaPath: 'global.exe' });
    s.instances.saveSettings(s.id, { javaPath: 'own.exe' });
    let d = s.analyze(wrong);
    assert.equal(d.fix.label, 'Use the Java from the launcher settings');
    await s.fix(d);
    assert.equal(s.instances.get(s.id).settings.javaPath, null);
    assert.equal(s.settings.get().javaPath, 'global.exe');
    d = s.analyze(wrong);
    assert.match(await s.fix(d), /automatically/);
    assert.equal(s.settings.get().javaPath, '');
  } finally {
    s.box.cleanup();
  }
});

test('a refused Java argument is explained', () => {
  const s = setup();
  try {
    s.settings.save({ jvmArgs: '-XX:+Nope' });
    const d = s.analyze(["Unrecognized VM option 'Nope'", 'Error: Could not create the Java Virtual Machine.']);
    assert.match(d.explanation, /Unrecognized VM option 'Nope'.*Settings, under Advanced/);
  } finally {
    s.box.cleanup();
  }
});

test('Vulkan failures offer OpenGL where Minecraft takes the choice', async () => {
  const s = setup();
  try {
    const lost = ['Using graphics backend Vulkan, using drivers: x', 'java.lang.IllegalStateException: Failed to submit: VK_ERROR_DEVICE_LOST'];
    let d = s.analyze(lost);
    assert.equal(d.title, 'Vulkan stopped working');
    assert.equal(d.fix, null, 'the game is not known to take the argument');

    clientJar(s.box, '26.4', '..graphicsBackend..');
    d = s.analyze(lost);
    assert.equal(d.fix.label, 'Start with OpenGL');
    assert.equal(s.analyze(['#', '# C  [vulkan-1.dll+0x1a2b]']).fix.label, 'Start with OpenGL');
    assert.equal(s.analyze(['Failed to create backend Vulkan', 'java.lang.RuntimeException: No supported graphics backend was found.']).fix.label, 'Start with OpenGL');
    assert.match(s.analyze(['[Render thread/INFO]: Backend library: GLFW 3']).title, /starting its graphics/);
    await s.fix(d);
    assert.equal(s.instances.get(s.id).settings.graphicsBackend, 'opengl');
    assert.equal(s.analyze(lost).fix, null, 'already on OpenGL');
  } finally {
    s.box.cleanup();
  }
});

test('a crash on OpenGL is not blamed on Vulkan', () => {
  const s = setup();
  try {
    clientJar(s.box, '26.4', 'graphicsBackend');
    const fallback = ['Failed to create backend Vulkan', 'VK_ERROR_INITIALIZATION_FAILED', 'Using graphics backend OpenGL, using drivers: x', 'java.lang.NullPointerException'];
    assert.equal(s.analyze(fallback), null);
    const mod = ['Backend library: GLFW 3', 'Using graphics backend Vulkan, using drivers: x', 'java.lang.NullPointerException: mod bug'];
    assert.equal(s.analyze(mod), null);
  } finally {
    s.box.cleanup();
  }
});

test("an error out of the game's Vulkan code counts, a mention further down doesn't", () => {
  const s = setup();
  try {
    const dir = path.join(s.instances.dir(s.id), 'crash-reports');
    fs.mkdirSync(dir, { recursive: true });
    const vulkan = 'com.mojang.renderpearl.backend.vulkan.VulkanDevice.create(VulkanDevice.java:9)';
    const report = (stack) => fs.writeFileSync(path.join(dir, 'crash-1.txt'), `---- Minecraft Crash Report ----\nDescription: Rendering\n\njava.lang.IllegalStateException: no\n${stack.map((l) => `\tat ${l}\n`).join('')}\n`);
    report(['org.lwjgl.Checks.check(Checks.java:1)', vulkan]);
    assert.equal(s.analyze([]).title, 'Vulkan stopped working');
    report(['a.B.c(B.java:1)', 'a.B.d(B.java:1)', 'a.B.e(B.java:1)', 'a.B.f(B.java:1)', 'a.B.g(B.java:1)', vulkan]);
    assert.equal(s.analyze([]).title, 'Minecraft crashed');
  } finally {
    s.box.cleanup();
  }
});

test('Vulkan failed at the start, the game ran on OpenGL and a mod crashed it later: not Vulkan', () => {
  const s = setup();
  try {
    clientJar(s.box, '26.4', 'graphicsBackend');
    const dir = path.join(s.instances.dir(s.id), 'crash-reports');
    fs.mkdirSync(dir, { recursive: true });
    const report = (backend) => fs.writeFileSync(path.join(dir, 'crash-1.txt'), [
      '---- Minecraft Crash Report ----', 'Description: Ticking entity', '', 'java.lang.NullPointerException: null', '\tat some.mod.Thing.tick(Thing.java:1)', '',
      '-- System Details --', 'Details:', `\tGraphics Backend: ${backend}`, '\tBackend failure message: Failed to create instance: VK_ERROR_INCOMPATIBLE_DRIVER', '',
    ].join('\n'));
    report('OpenGL');
    // the log line that says OpenGL is long gone, or was never seen (a game found running)
    for (const lines of [[], Array(800).fill('[CHAT] hi')]) assert.equal(s.analyze(lines).title, 'Minecraft crashed');
    assert.equal(s.analyze(['[Some Mod] no Vulkan here: VK_ERROR_INITIALIZATION_FAILED']).title, 'Minecraft crashed');
    // why an earlier try failed is no reason, whatever it ran on; an error of this run is
    report('Vulkan');
    assert.equal(s.analyze([]).title, 'Minecraft crashed');
    assert.equal(s.analyze(['java.lang.IllegalStateException: Failed to submit: VK_ERROR_DEVICE_LOST']).title, 'Vulkan stopped working');
  } finally {
    s.box.cleanup();
  }
});
