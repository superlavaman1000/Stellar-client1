// The launcher's own updates never download next to a running game (updater.js).
const test = require('node:test');
const assert = require('node:assert/strict');
const { EventEmitter } = require('node:events');
const { sandbox } = require('./helpers');

function setup() {
  const box = sandbox();
  const fake = new EventEmitter();
  const downloads = [];
  const s = { box, fake, downloads, updater: box.load('updater'), playing: false, checks: 0 };
  fake.checkForUpdates = async () => {
    s.checks++;
    fake.emit('checking-for-update');
    fake.emit('update-available', { version: '9.9.9' });
  };
  fake.downloadUpdate = (token) => new Promise((resolve, reject) => {
    downloads.push({ token });
    token.onCancel(() => reject(new Error('cancelled')));
  });
  s.start = () => s.updater.start(() => {}, { isBusy: () => s.playing, updater: fake, quit() {} });
  return s;
}

test('nothing is checked or downloaded while a game runs, then it is', () => {
  const s = setup();
  try {
    s.playing = true;
    s.start();
    assert.equal(s.fake.autoDownload, false);
    assert.equal(s.checks, 0);
    s.updater.check({ asked: true }); // the button in Settings still answers
    assert.equal(s.checks, 1);
    assert.equal(s.downloads.length, 0);
    assert.deepEqual([s.updater.status().status, s.updater.status().version], ['held', '9.9.9']);
    s.playing = false;
    s.updater.check(); // the game closed
    assert.equal(s.downloads.length, 1);
    s.updater.check();
    assert.equal(s.downloads.length, 1, 'one download at a time');
  } finally {
    s.box.cleanup();
  }
});

test('a game that starts stops the download, and it starts again afterwards', async () => {
  const s = setup();
  try {
    s.start();
    assert.equal(s.updater.status().status, 'downloading');
    s.playing = true;
    s.updater.gameStarted();
    assert.equal(s.downloads[0].token.cancelled, true);
    s.fake.emit('download-progress', { percent: 50 });
    assert.equal(s.updater.status().status, 'held');
    await new Promise((r) => setImmediate(r));
    s.playing = false;
    s.updater.check();
    assert.equal(s.downloads.length, 2);
    // Downloaded while the next game runs: installing waits as before.
    s.playing = true;
    s.fake.emit('update-downloaded', { version: '9.9.9' });
    assert.equal(s.updater.status().status, 'waiting');
    s.updater.check({ asked: true });
    assert.equal(s.downloads.length, 2);
  } finally {
    s.box.cleanup();
  }
});
