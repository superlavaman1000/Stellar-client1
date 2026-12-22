// Play doesn't wait for websites when everything is already on this PC, and still gets updates for next time.
// fetch is a stand-in: "slow" requests only answer when the test lets them.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { sandbox } = require('./helpers');

const RELEASES = [{ tag_name: 'v1', assets: [] }];

function setup(answer) {
  const box = sandbox();
  const real = global.fetch;
  const asked = [];
  global.fetch = async (url) => {
    asked.push(String(url));
    const body = await answer(String(url));
    if (body instanceof Error) throw body;
    return { ok: true, status: 200, json: async () => body };
  };
  return { box, asked, done: () => { global.fetch = real; box.cleanup(); } };
}

const put = (file, text) => {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, text);
};
const until = async (check) => {
  for (let i = 0; i < 200 && !check(); i++) await new Promise((r) => setTimeout(r, 5));
  assert.ok(check(), 'timed out');
};

test('an installed Minecraft version needs no request', async () => {
  const t = setup(() => new Error('offline'));
  try {
    const versions = path.join(t.box.root, 'versions');
    put(path.join(versions, '26.3', '26.3.json'), JSON.stringify({ id: '26.3', libraries: [] }));
    const v = await t.box.load('versions').resolveVersion({ mcVersion: '26.3', loader: 'vanilla' });
    assert.equal(v.jar, '26.3');
    assert.deepEqual(t.asked, []);
  } finally {
    t.done();
  }
});

test('a damaged version file is downloaded again', async () => {
  const t = setup((url) => (url.includes('manifest') ? { versions: [{ id: '26.3', url: 'https://x/26.3.json' }] } : { id: '26.3', libraries: [] }));
  try {
    const file = path.join(t.box.root, 'versions', '26.3', '26.3.json');
    put(file, '{"id": "26.');
    assert.equal((await t.box.load('versions').resolveVersion({ mcVersion: '26.3', loader: 'vanilla' })).id, '26.3');
    assert.equal(JSON.parse(fs.readFileSync(file, 'utf8')).id, '26.3');
  } finally {
    t.done();
  }
});

test('background: the saved copy comes back at once and the fresh one is there next time', async () => {
  let release;
  const gate = new Promise((r) => { release = r; });
  const t = setup(async () => { await gate; return { n: 2 }; });
  try {
    const { cachedJson } = t.box.load('download');
    const file = path.join(t.box.root, 'meta', 'list.json');
    put(file, '{"n":1}');
    assert.deepEqual(await cachedJson('https://x/list', file, { background: true }), { n: 1 });
    release();
    await until(() => fs.readFileSync(file, 'utf8') === '{"n":2}');
    assert.deepEqual(fs.readdirSync(path.dirname(file)), ['list.json']);
    // No saved copy, or a damaged one: this time it waits.
    fs.writeFileSync(file, '{"n":');
    assert.deepEqual(await cachedJson('https://x/list', file, { background: true }), { n: 2 });
  } finally {
    t.done();
  }
});

test('Play uses a release list up to an hour old and refreshes it behind the start', async () => {
  let answer = RELEASES;
  const t = setup(async () => answer);
  const now = Date.now;
  try {
    const { fetchReleases } = t.box.load('stellar')._internal;
    await fetchReleases();
    answer = new Promise(() => {}); // GitHub stops answering
    Date.now = () => now() + 20 * 60 * 1000;
    assert.equal(await fetchReleases({ play: true }), RELEASES);
    await until(() => t.asked.length === 2);
    answer = [{ tag_name: 'v2', assets: [] }];
    Date.now = () => now() + 2 * 60 * 60 * 1000;
    assert.equal((await fetchReleases({ play: true }))[0].tag_name, 'v2');
  } finally {
    Date.now = now;
    t.done();
  }
});
