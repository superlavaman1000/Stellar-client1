const test = require('node:test');
const assert = require('node:assert');
const { healthUrl, readHealth, health, isInvite } = require('../src/main/community');

test("the health address follows Social's own address", () => {
  assert.equal(healthUrl('wss://abc-def.trycloudflare.com'), 'https://abc-def.trycloudflare.com/health');
  assert.equal(healthUrl('wss://abc.trycloudflare.com/'), 'https://abc.trycloudflare.com/health');
  assert.equal(healthUrl('ws://127.0.0.1:8790'), 'http://127.0.0.1:8790/health');
  assert.equal(healthUrl(''), '');
  assert.equal(healthUrl('https://example.com'), '');
  assert.equal(healthUrl('javascript:alert(1)'), '');
});

test('only counts and a real Discord invite are taken from the answer', () => {
  assert.deepStrictEqual(readHealth({ ok: true, online: 42, playing: 30, dev: false, discord: 'https://discord.gg/Stellar1' }), {
    online: 42,
    playing: 30,
    discord: 'https://discord.gg/Stellar1',
  });
  // An older server: no playing count, no invite.
  assert.deepStrictEqual(readHealth({ ok: true, online: 3 }), { online: 3, playing: null, discord: '' });
  assert.equal(readHealth({ ok: true, online: -1 }), null);
  assert.equal(readHealth({ ok: true, online: '42' }), null);
  assert.equal(readHealth({ ok: false, online: 1 }), null);
  assert.equal(readHealth(null), null);
  assert.equal(readHealth({ ok: true, online: 1, discord: 'https://evil.example/discord.gg/x' }).discord, '');
  assert.ok(isInvite('https://discord.com/invite/abc-123'));
  assert.ok(!isInvite('http://discord.gg/abc'));
});

test('offline or no address: nothing, never a made-up number; answers are cached for 30 seconds', async () => {
  let calls = 0;
  const ok = async (url) => {
    calls++;
    assert.equal(url, 'https://one.trycloudflare.com/health');
    return { ok: true, json: async () => ({ ok: true, online: 7, playing: 5 }) };
  };
  assert.equal(await health('', ok, 1000), null);
  assert.equal(calls, 0);
  assert.deepStrictEqual(await health('wss://one.trycloudflare.com', ok, 1000), { online: 7, playing: 5, discord: '' });
  await health('wss://one.trycloudflare.com', ok, 20000);
  assert.equal(calls, 1);
  await health('wss://one.trycloudflare.com', ok, 40000);
  assert.equal(calls, 2);

  const down = async () => {
    throw new Error('ECONNREFUSED');
  };
  assert.equal(await health('wss://two.trycloudflare.com', down, 50000), null);
  const bad = async () => ({ ok: false, status: 502, json: async () => ({}) });
  assert.equal(await health('wss://three.trycloudflare.com', bad, 60000), null);
});
