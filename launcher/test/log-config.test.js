// Log4Shell protection for versions before 1.18.1 (log-config.js) and its XML output as normal log lines.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { sandbox } = require('./helpers');

const CONFIG = '<Configuration/>';
const SHA1 = crypto.createHash('sha1').update(CONFIG).digest('hex');
const version = (log4j, id = 'client-1.7.xml') => ({
  libraries: [{ name: 'com.mojang:other:1.0' }, ...(log4j ? [{ name: `org.apache.logging.log4j:log4j-core:${log4j}` }] : [])],
  logging: { client: { argument: '-Dlog4j.configurationFile=${path}', type: 'log4j2-xml', file: { id, url: 'https://example.invalid/c.xml', sha1: SHA1, size: CONFIG.length } } },
});

test('only versions with a Log4j from before the fix are protected', async () => {
  const box = sandbox();
  try {
    const { needsProtection, logArgs } = box.load('log-config');
    for (const old of ['2.0-beta9', '2.8.1', '2.14.1']) assert.equal(needsProtection(version(old)), true, old);
    for (const fixed of ['2.17.0', '2.22.1', '2.26.0']) assert.equal(needsProtection(version(fixed)), false, fixed);
    assert.equal(needsProtection(version(null)), false, 'before 1.7 there is no Log4j');
    assert.deepEqual(await logArgs(version('2.26.0'), () => assert.fail('nothing to download')), []);
  } finally {
    box.cleanup();
  }
});

test("Mojang's configuration is downloaded once, checked every time, and passed to Java", async () => {
  const box = sandbox();
  try {
    const { logArgs } = box.load('log-config');
    const file = path.join(box.root, 'assets', 'log_configs', 'client-1.7.xml');
    const asked = [];
    const download = async (task) => {
      asked.push(task);
      fs.mkdirSync(path.dirname(task.path), { recursive: true });
      fs.writeFileSync(task.path, CONFIG);
    };
    const want = ['-Dlog4j2.formatMsgNoLookups=true', `-Dlog4j.configurationFile=${file}`];
    assert.deepEqual(await logArgs(version('2.0-beta9'), download), want);
    assert.equal(asked[0].sha1, SHA1);
    assert.deepEqual(await logArgs(version('2.0-beta9'), download), want);
    assert.equal(asked.length, 1);
    fs.writeFileSync(file, CONFIG.replace('C', 'X')); // same size, other contents
    await logArgs(version('2.0-beta9'), download);
    assert.equal(asked.length, 2);
    const offline = async () => {
      throw new Error('fetch failed');
    };
    await assert.rejects(logArgs(version('2.8.1', 'other.xml'), offline), /fetch failed/, 'never started unprotected without a word');
  } finally {
    box.cleanup();
  }
});

test('XML events become normal lines, everything else passes', () => {
  const box = sandbox();
  try {
    const { plainLog } = box.load('log-config');
    const out = [];
    const line = plainLog((l) => out.push(l));
    [
      'plain line',
      '<log4j:Event logger="net.minecraft.client.Minecraft" timestamp="1700000000000" level="WARN" thread="Client &amp; thread">',
      '  <log4j:Message><![CDATA[a <b> & ]]>]]&gt;<![CDATA[ c',
      'second line]]></log4j:Message>',
      '  <log4j:Throwable><![CDATA[java.lang.OutOfMemoryError: Java heap space',
      '\tat x.Y.z(Y.java:1)',
      ']]></log4j:Throwable>',
      '</log4j:Event>',
      'after',
      '<log4j:Event logger="x" timestamp="1" level="INFO" thread="t">',
      '  cut off',
    ].forEach((l) => line(l));
    line.end();
    assert.equal(out[0], 'plain line');
    assert.match(out[1], /^\[\d\d:\d\d:\d\d\] \[Client & thread\/WARN\]: a <b> & \]\]> c$/);
    assert.deepEqual(out.slice(2), [
      'second line',
      'java.lang.OutOfMemoryError: Java heap space',
      '\tat x.Y.z(Y.java:1)',
      'after',
      '<log4j:Event logger="x" timestamp="1" level="INFO" thread="t">',
      '  cut off',
    ]);
  } finally {
    box.cleanup();
  }
});
