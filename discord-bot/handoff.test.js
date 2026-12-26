const test = require('node:test')
const assert = require('node:assert')
const { readLease, heldByOther, newer } = require('./handoff')

test('reads the lease written in the sync message', () => {
  const msg = { content: 'Stellar bot • on • PC\n`lease:{"id":"a","label":"PC","since":1}`' }
  assert.deepEqual(readLease(msg), { id: 'a', label: 'PC', since: 1 })
  assert.equal(readLease({ content: 'hello' }), null)
  assert.equal(readLease({ content: '`lease:{broken`' }), null)
  assert.equal(readLease(null), null)
})

test('another copy holds the bot only while its lease is fresh and not let go', () => {
  const now = 10_000_000
  const other = { id: 'other', label: 'PC 2' }
  assert.equal(heldByOther(other, now - 60_000, now, 'me'), true)
  assert.equal(heldByOther(other, now - 4 * 60_000, now, 'me'), false) // gone: crashed, asleep or off
  assert.equal(heldByOther({ ...other, released: true }, now - 1000, now, 'me'), false) // closed normally
  assert.equal(heldByOther({ id: 'me' }, now - 1000, now, 'me'), false)
  assert.equal(heldByOther(null, now, now, 'me'), false)
  assert.equal(heldByOther({ ...other, host: 'pc1' }, now - 1000, now, 'me', 'pc1'), false) // this PC's old copy
  assert.equal(heldByOther({ ...other, host: 'pc2' }, now - 1000, now, 'me', 'pc1'), true)
})

test('the newer memory wins; this PC wins a tie', () => {
  const local = { savedAt: 5, ready: true }
  assert.equal(newer(local, { savedAt: 9 }).savedAt, 9)
  assert.equal(newer(local, { savedAt: 2 }), local)
  assert.equal(newer(local, { savedAt: 5 }), local)
  assert.equal(newer(local, null), local)
  assert.equal(newer({ ready: false }, { savedAt: 1 }).savedAt, 1) // a fresh PC takes Discord's
})
