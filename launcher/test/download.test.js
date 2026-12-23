// Downloads and lookups (main/download.js): a stalled or dropped connection, a damaged file, two installs that want
// the same file, and saved copies when the network is slow or gone. The server is a tiny one on this PC.
const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('crypto');
const fs = require('fs');
const http = require('http');
const path = require('path');
const { sandbox } = require('./helpers');

const sha1 = (data) => crypto.createHash('sha1').update(data).digest('hex');
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

/** A sandbox plus a server that answers with handler(req, res, n), n counting the requests for that path. */
async function setup(handler) {
  const box = sandbox();
  const hits = {};
  const server = http.createServer((req, res) => {
    hits[req.url] = (hits[req.url] || 0) + 1;
    handler(req, res, hits[req.url]);
  });
  await new Promise((r) => server.listen(0, '127.0.0.1', r));
  const done = async () => {
    server.closeAllConnections();
    await new Promise((r) => server.close(r));
    box.cleanup();
  };
  return { box, hits, dl: box.load('download'), url: `http://127.0.0.1:${server.address().port}`, dir: path.join(box.root, 'files'), done };
}

test('a connection that drops half way through the file is tried again, and only the whole file gets the name', async () => {
  const data = crypto.randomBytes(200000);
  const t = await setup((req, res, n) => {
    res.writeHead(200, { 'content-length': data.length });
    if (n === 1) {
      res.write(data.subarray(0, 90000));
      setTimeout(() => res.destroy(), 20);
    } else res.end(data);
  });
  try {
    const dest = path.join(t.dir, 'lib.jar');
    assert.equal(await t.dl.downloadFile({ url: `${t.url}/lib`, path: dest, sha1: sha1(data), size: data.length }), true);
    assert.equal(t.hits['/lib'], 2);
    assert.ok(fs.readFileSync(dest).equals(data));
    assert.deepEqual(fs.readdirSync(t.dir), ['lib.jar'], 'no temp file left');
    // there already: nothing is asked
    assert.equal(await t.dl.downloadFile({ url: `${t.url}/lib`, path: dest, sha1: sha1(data), size: data.length }), false);
    assert.equal(t.hits['/lib'], 2);
  } finally {
    await t.done();
  }
});

test('a wrong checksum is downloaded again; one that stays wrong fails and leaves nothing behind', async () => {
  const good = Buffer.from('the right file');
  const t = await setup((req, res, n) => res.end(req.url === '/bad' || n === 1 ? 'something else' : good));
  try {
    const dest = path.join(t.dir, 'a.jar');
    await t.dl.downloadFile({ url: `${t.url}/once`, path: dest, sha1: sha1(good) });
    assert.equal(t.hits['/once'], 2);
    assert.ok(fs.readFileSync(dest).equals(good));

    const old = path.join(t.dir, 'b.jar');
    fs.writeFileSync(old, 'old');
    await assert.rejects(t.dl.downloadFile({ url: `${t.url}/bad`, path: old, sha1: sha1(good), size: good.length }, { tries: 2 }), /Checksum mismatch/);
    assert.equal(fs.readFileSync(old, 'utf8'), 'old', 'the old file stays until the new one is right');
    assert.deepEqual(fs.readdirSync(t.dir).sort(), ['a.jar', 'b.jar']);
    // no checksum: at least the size has to be right
    await assert.rejects(t.dl.downloadFile({ url: `${t.url}/bad`, path: path.join(t.dir, 'c.jar'), size: 5 }, { tries: 1 }), /Checksum mismatch/);
  } finally {
    await t.done();
  }
});

test('a server that goes quiet is given up on; one that is only slow is not', async () => {
  const t = await setup(async (req, res, n) => {
    if (req.url === '/slow') {
      // longer in total than the stall limit, but something arrives all the time
      for (let i = 0; i < 10; i++) {
        res.write('x'.repeat(10));
        await sleep(200);
      }
      return res.end();
    }
    if (n === 1 && req.url === '/headers') return; // no answer at all
    if (n === 1) return res.write('half'); // starts, then nothing
    res.end('whole');
  });
  try {
    const opts = { stallMs: 1500 }; // far more than the 200 ms between pieces, so a busy PC doesn't fail this
    await t.dl.downloadFile({ url: `${t.url}/slow`, path: path.join(t.dir, 'slow'), size: 100 }, opts);
    assert.equal(t.hits['/slow'], 1);
    for (const name of ['headers', 'body']) {
      await t.dl.downloadFile({ url: `${t.url}/${name}`, path: path.join(t.dir, name), size: 5 }, opts);
      assert.equal(t.hits[`/${name}`], 2, name);
      assert.equal(fs.readFileSync(path.join(t.dir, name), 'utf8'), 'whole');
    }
    // a time-out counts as "no internet" for the player's message and the offline fallbacks
    const quiet = await t.dl.fetchJson(`${t.url}/never`, { tries: 1, stallMs: 100 }).catch((e) => e);
    assert.equal(t.box.load('friendly').isNetworkError(quiet), true);
  } finally {
    await t.done();
  }
});

test('a missing file (404) is not asked for again, a busy server (503) is', async () => {
  const t = await setup((req, res, n) => {
    if (req.url === '/busy' && n === 2) return res.end('{"ok":true}');
    res.statusCode = req.url === '/busy' ? 503 : 404;
    res.end('no');
  });
  try {
    await assert.rejects(t.dl.fetchJson(`${t.url}/missing`), (e) => e.status === 404);
    assert.equal(t.hits['/missing'], 1);
    assert.deepEqual(await t.dl.fetchJson(`${t.url}/busy`), { ok: true });
  } finally {
    await t.done();
  }
});

test('two installs that want the same file at once share one download', async () => {
  const data = crypto.randomBytes(50000);
  const t = await setup(async (req, res, n) => {
    await sleep(50);
    if (req.url === '/flaky' && n === 1) {
      res.statusCode = 404;
      return res.end();
    }
    res.end(data);
  });
  try {
    const task = { url: `${t.url}/lib`, path: path.join(t.dir, 'lib.jar'), sha1: sha1(data), size: data.length };
    const got = await Promise.all([t.dl.downloadFile(task), t.dl.downloadFile({ ...task }), t.dl.downloadFile({ ...task })]);
    assert.equal(t.hits['/lib'], 1);
    assert.deepEqual(got, [true, false, false]);
    // the first one failing doesn't fail the other
    const flaky = { ...task, url: `${t.url}/flaky`, path: path.join(t.dir, 'flaky.jar') };
    const res = await Promise.allSettled([t.dl.downloadFile(flaky), t.dl.downloadFile(flaky)]);
    assert.deepEqual(res.map((r) => r.status), ['rejected', 'fulfilled']);
    assert.deepEqual(fs.readdirSync(t.dir).sort(), ['flaky.jar', 'lib.jar']);
  } finally {
    await t.done();
  }
});

test('downloadAll: counts up to the total; one file that can\'t be had stops the rest before it throws', async () => {
  const t = await setup(async (req, res) => {
    if (req.url === '/missing') {
      res.statusCode = 404;
      return res.end();
    }
    await sleep(30);
    res.end('x');
  });
  try {
    const task = (name) => ({ url: `${t.url}/${name}`, path: path.join(t.dir, name), size: 1 });
    const seen = [];
    let own = 0;
    await t.dl.downloadAll(['a', 'b', 'c'].map((n) => ({ ...task(n), onDone: () => own++ })), (done, total) => seen.push([done, total]), 2);
    assert.deepEqual(seen[0], [0, 3]);
    assert.deepEqual(seen.at(-1), [3, 3]);
    assert.equal(own, 3);

    const many = ['missing', ...Array.from({ length: 40 }, (_, i) => `n${i}`)].map(task);
    await assert.rejects(t.dl.downloadAll(many, () => {}, 4), /HTTP 404/);
    const asked = Object.keys(t.hits).length;
    await sleep(80);
    assert.equal(Object.keys(t.hits).length, asked, 'nothing goes on in the background');
    assert.ok(asked < 15, `${asked} files asked for`);
    assert.ok(!fs.readdirSync(t.dir).some((f) => f.endsWith('.part')));
  } finally {
    await t.done();
  }
});

test('cachedJson: fresh enough is not asked for, no answer falls back to the saved copy, a broken copy is replaced', async () => {
  let up = true;
  const t = await setup((req, res, n) => {
    if (!up) return res.destroy();
    res.end(JSON.stringify({ n }));
  });
  try {
    const file = path.join(t.dir, 'list.json');
    const url = `${t.url}/list`;
    assert.deepEqual(await t.dl.cachedJson(url, file), { n: 1 });
    assert.deepEqual(await t.dl.cachedJson(url, file, { maxAge: 60000 }), { n: 1 });
    assert.deepEqual(await t.dl.cachedJson(url, file, { immutable: true }), { n: 1 });
    assert.equal(t.hits['/list'], 1);
    assert.deepEqual(await t.dl.cachedJson(url, file), { n: 2 });
    // old, in the background: the saved one now, the new one next time
    assert.deepEqual(await t.dl.cachedJson(url, file, { background: true }), { n: 2 });
    for (let i = 0; i < 50 && JSON.parse(fs.readFileSync(file, 'utf8')).n !== 3; i++) await sleep(10);
    assert.deepEqual(await t.dl.cachedJson(url, file, { maxAge: 60000 }), { n: 3 });

    up = false;
    assert.deepEqual(await t.dl.cachedJson(url, file), { n: 3 });
    fs.writeFileSync(file, '{"n":');
    await assert.rejects(t.dl.cachedJson(url, file));
    up = true;
    assert.ok((await t.dl.cachedJson(url, file, { immutable: true })).n > 3);
  } finally {
    await t.done();
  }
});

test('mapLimit: keeps the order and never runs more than the limit', async () => {
  const box = sandbox();
  const { mapLimit } = box.load('download');
  let running = 0;
  let most = 0;
  const out = await mapLimit([5, 1, 4, 2, 3], 2, async (n) => {
    most = Math.max(most, ++running);
    await sleep(n * 3);
    running--;
    return n * 10;
  });
  assert.deepEqual(out, [50, 10, 40, 20, 30]);
  assert.equal(most, 2);
  box.cleanup();
});
