// Game output goes to the window in batches: every line, in order, and nothing left behind when the game stops.
const test = require('node:test');
const assert = require('node:assert/strict');
const { logBatcher } = require('../src/main/log-batcher');

test('lines printed together arrive together, and flush sends the rest at once', async () => {
  const sent = [];
  const log = logBatcher((lines) => sent.push(lines), { wait: 10 });
  log.add('a');
  log.add('b');
  assert.deepEqual(sent, []);
  await new Promise((r) => setTimeout(r, 30));
  assert.deepEqual(sent, [['a', 'b']]);
  log.add('c');
  log.flush();
  log.flush();
  assert.deepEqual(sent, [['a', 'b'], ['c']]);
  await new Promise((r) => setTimeout(r, 30));
  assert.equal(sent.length, 2, 'the timer was cancelled');
});

test('a flood keeps only what the window shows', () => {
  const sent = [];
  const log = logBatcher((lines) => sent.push(lines));
  for (let i = 0; i < 5000; i++) log.add(String(i));
  log.flush();
  assert.equal(sent[0].length, 2000);
  assert.equal(sent[0].at(-1), '4999');
});
