const test = require('node:test')
const assert = require('node:assert/strict')
const { notes, plan } = require('./releases')

const body = `**New to Stellar?** Download **Stellar-Launcher-Setup-0.11.4.exe** below and run it.

**Already installed?** The launcher updates itself; you don't need to download anything.

## What's new in 0.11.4

- **ViaFabricPlus is now off by default.** Some servers kick players who use it.
- **New switch.** On your Stellar instance's page.

_Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft._


**Full Changelog**: https://github.com/x/y/compare/v0.11.3...v0.11.4`

test('notes keep only the "What\'s new" list', () => {
  assert.equal(
    notes(body),
    "- **ViaFabricPlus is now off by default.** Some servers kick players who use it.\n- **New switch.** On your Stellar instance's page.",
  )
  assert.equal(notes(''), 'A new version of Stellar Client is out.')
  assert.ok(notes('x '.repeat(3000)).length <= 3802)
})

test('plan: first run posts the last week, later runs post only new tags, oldest first', () => {
  const now = Date.parse('2026-12-20T03:00:00Z')
  const list = [
    { tag_name: 'v0.11.4', published_at: '2026-12-20T02:59:35Z' },
    { tag_name: 'v0.11.3', published_at: '2026-12-20T01:40:52Z' },
    { tag_name: 'v0.10.0', published_at: '2026-12-01T00:00:00Z' },
  ]
  const first = plan(list, undefined, now)
  assert.deepEqual(first.send.map((r) => r.tag_name), ['v0.11.3', 'v0.11.4'])
  assert.deepEqual(first.skip.map((r) => r.tag_name), ['v0.10.0'])
  const later = plan(list, ['v0.10.0', 'v0.11.3'], now)
  assert.deepEqual(later.send.map((r) => r.tag_name), ['v0.11.4'])
  assert.deepEqual(plan(list, ['v0.10.0', 'v0.11.3', 'v0.11.4'], now).send, [])
})
