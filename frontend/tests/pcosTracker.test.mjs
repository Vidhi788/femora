import test from 'node:test'
import assert from 'node:assert/strict'
import { trackerRows } from '../src/pages/pcosTracker.js'

test('no history or one start does not imply a missed period', () => {
  assert.deepEqual(trackerRows('0'), [])
  assert.equal(trackerRows('1,2026-12-01,0').at(-1)[1], 'Needs two consecutive starts')
})
test('excluded intervals are visible and variability uses the range', () => {
  const rows = Object.fromEntries(trackerRows('4,2026-12-01,2,40,60,50.0,50.0,60'))
  assert.equal(rows.Difference, '20 days')
  assert.ok(rows['Missing logs'])
  assert.equal(rows['Long gap'], undefined)
})
test('more than 90 days is distinct from 90', () => {
  for (const n of [90,91]) {
    const rows = Object.fromEntries(trackerRows(`2,2026-12-01,1,${n},${n},${n},${n},${n}`))
    assert.equal(Boolean(rows['Long gap']), n > 90)
  }
})
