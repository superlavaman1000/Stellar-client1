// Run by launch.test.js: a launcher that starts a game and is gone right after.
const fs = require('fs');
const path = require('path');
const { fakeLaunch } = require('./fake-launch');

const beat = process.argv[2];
const { id, box, launchModule } = fakeLaunch(`
  const fs = require('fs');
  let n = 0;
  process.stdout.on('error', () => {}); // like Java, which doesn't mind that nobody reads its output any more
  setInterval(() => {
    fs.writeFileSync(${JSON.stringify(beat)}, String(++n));
    console.log('beat ' + n);
    if (n > 200) process.exit(0);
  }, 50);
`);
launchModule.launchInstance(id, {
  onProgress() {},
  onLog(line) {
    if (line !== 'beat 2') return;
    const { pid } = JSON.parse(fs.readFileSync(path.join(box.root, 'running.json'), 'utf8'))[id];
    process.stdout.write(JSON.stringify({ pid, root: box.root }), () => process.exit(0));
  },
  onState() {},
});
