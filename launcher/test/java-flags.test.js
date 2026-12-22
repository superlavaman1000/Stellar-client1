// The Java flags the launcher starts the game with, per setting and Java version.
const test = require('node:test');
const assert = require('node:assert/strict');
const { sandbox } = require('./helpers');

test('each setting picks its collector, and newer flags only go to a Java that has them', () => {
  const box = sandbox();
  try {
    const { performanceFlags } = box.load('launch');
    assert.deepEqual(performanceFlags('default', 25), []);
    for (const java of [8, 17, 21, 25]) {
      const flags = performanceFlags('optimized', java);
      assert.ok(flags.includes('-XX:+UseG1GC'));
      assert.equal(flags.includes('-XX:+UseCompactObjectHeaders'), java >= 25);
      // Without this an older custom Java would refuse to start.
      assert.equal(flags.includes('-XX:+IgnoreUnrecognizedVMOptions'), java >= 25);
    }
    assert.ok(performanceFlags('lowlatency', 8).includes('-XX:+UseG1GC'), 'no ZGC on Java 8');
    assert.ok(performanceFlags('lowlatency', 21).includes('-XX:+ZGenerational'));
    assert.ok(!performanceFlags('lowlatency', 25).includes('-XX:+ZGenerational'), 'gone from Java 24 on');
  } finally {
    box.cleanup();
  }
});
