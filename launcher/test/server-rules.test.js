// data/server-rules.json: the features Stellar switches off on servers that forbid them. Every client downloads
// this file straight from GitHub, so a mistake in it reaches players at once: check it here before a push.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');

const repo = path.join(__dirname, '..', '..');
const data = JSON.parse(fs.readFileSync(path.join(repo, 'data/server-rules.json'), 'utf8'));

/** Every id the mod knows: modules are made as super("id", "Name", ...) or new Something("id", "Name", ...). */
function moduleIds() {
  const ids = new Set();
  const walk = (dir) => {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) walk(full);
      else if (entry.name.endsWith('.java')) {
        // Only calls that go on with a description: settings are ("id", "Name", value).
        const src = fs.readFileSync(full, 'utf8');
        for (const m of src.matchAll(/(?:\bsuper|\bnew\s+\w+)\(\s*"([a-z0-9_]+)",\s*"(?:[^"\\]|\\.)+",\s*"/g)) ids.add(m[1]);
      }
    }
  };
  walk(path.join(repo, 'src/main/java/com/stellarclient'));
  return ids;
}

/** The features besides whole modules (ServerRules.PARTS). */
function parts() {
  const src = fs.readFileSync(path.join(repo, 'src/main/java/com/stellarclient/data/ServerRules.java'), 'utf8');
  const list = src.match(/PARTS = Set\.of\(([^)]*)\)/);
  assert.ok(list, 'ServerRules.PARTS not found');
  return [...list[1].matchAll(/"([a-z_]+)"/g)].map((m) => m[1]);
}

test('the file has servers, and each has the fields the mod reads', () => {
  assert.ok(Array.isArray(data.servers) && data.servers.length);
  for (const s of data.servers) {
    assert.equal(typeof s.name, 'string');
    assert.ok(s.name.trim(), 'a server without a name');
    assert.ok(Array.isArray(s.match) && s.match.length, `${s.name}: match`);
    assert.ok(Array.isArray(s.off) && s.off.length, `${s.name}: off`);
    assert.equal(new Set(s.off).size, s.off.length, `${s.name}: a feature listed twice`);
    assert.ok(typeof s.why === 'string' && s.why.trim(), `${s.name}: why`);
  }
});

test('addresses are bare lower-case domains, and no server is listed twice', () => {
  const seen = new Set();
  for (const s of data.servers) {
    for (const m of s.match) {
      assert.match(m, /^[a-z0-9-]+(\.[a-z0-9-]+)+$/, `${s.name}: ${m}`);
      assert.ok(!seen.has(m), `${m} is listed twice`);
      seen.add(m);
    }
  }
});

test('every switched-off feature exists in the mod', () => {
  const modules = moduleIds();
  for (const id of ['freelook', 'minimap', 'zoom']) assert.ok(modules.has(id), `the scan should find ${id}`);
  const known = new Set([...modules, ...parts()]);
  for (const s of data.servers) for (const id of s.off) assert.ok(known.has(id), `${s.name}: unknown feature "${id}"`);
});

test('the parts a rule can name are really checked somewhere in the mod', () => {
  const root = path.join(repo, 'src/main/java/com/stellarclient');
  const all = fs.readdirSync(root, { recursive: true }).filter((f) => f.endsWith('.java'))
    .map((f) => fs.readFileSync(path.join(root, f), 'utf8')).join('\n');
  for (const id of parts()) assert.ok(all.includes(`allows("${id}")`), `nothing asks ServerRules.allows("${id}")`);
});

test('every server has the official page it came from, and the day the rule was read there', () => {
  const today = new Date(Date.now() + 24 * 3600 * 1000).toISOString().slice(0, 10); // a day of slack for time zones
  for (const s of data.servers) {
    const url = new URL(s.source);
    assert.equal(url.protocol, 'https:', `${s.name}: source`);
    // The server's own site, not somebody else's list.
    assert.ok(s.match.some((m) => url.hostname === m || url.hostname.endsWith(`.${m}`)), `${s.name}: ${url.hostname} isn't the server's own site`);
    if (s.read === null) {
      assert.ok(typeof s.note === 'string' && s.note.trim(), `${s.name}: an unread source needs a note`);
      continue;
    }
    assert.match(s.read, /^\d{4}-\d{2}-\d{2}$/, `${s.name}: read`);
    assert.ok(!Number.isNaN(Date.parse(s.read)) && s.read <= today, `${s.name}: read is not a past day`);
    assert.ok(typeof s.quote === 'string' && s.quote.trim(), `${s.name}: quote the rule`);
  }
});
