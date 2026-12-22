// Play skips looking at every asset and Java file while nothing changed, and notices when something did.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { sandbox } = require('./helpers');

function setup() {
  const box = sandbox();
  const real = global.fetch;
  const asked = [];
  global.fetch = async (url) => {
    asked.push(String(url));
    return { ok: true, status: 200, arrayBuffer: async () => new TextEncoder().encode('data').buffer };
  };
  const dir = path.join(box.root, 'things');
  const tasks = ['a/1', 'a/2', 'b/3'].map((p) => ({ url: `https://x/${p}`, path: path.join(dir, p), size: 4 }));
  return { box, asked, tasks, files: box.load('checked-files'), download: box.load('download'), done: () => { global.fetch = real; box.cleanup(); } };
}

test('a complete set is not looked at again until something changes', async () => {
  const t = setup();
  const run = (id = 'one') => t.files.downloadSet('set', id, t.tasks);
  try {
    assert.equal(await run(), false);
    assert.equal(t.asked.length, 3);
    assert.equal(await run(), true, 'nothing changed');
    assert.equal(await run('two'), false, 'another list of files');
    assert.equal(await run('two'), true);

    fs.rmSync(t.tasks[0].path);
    assert.equal(await run('two'), false, 'a file is gone');
    assert.equal(t.asked.length, 4);
    assert.ok(fs.existsSync(t.tasks[0].path), 'and back');

    fs.rmSync(path.dirname(t.tasks[2].path), { recursive: true });
    assert.equal(await run('two'), false, 'a folder is gone');
    assert.ok(fs.existsSync(t.tasks[2].path));

    assert.equal(await run('two'), true);
    assert.equal(await t.download.withVerification(() => run('two')), false, 'Repair always checks');
    t.files.forgetAll();
    assert.equal(await run('two'), false, 'after a crash');
  } finally {
    t.done();
  }
});

test('a check a week old is done again', async () => {
  const t = setup();
  const now = Date.now;
  try {
    await t.files.downloadSet('set', 'one', t.tasks);
    Date.now = () => now() + 8 * 24 * 3600 * 1000;
    assert.equal(await t.files.downloadSet('set', 'one', t.tasks), false);
  } finally {
    Date.now = now;
    t.done();
  }
});
