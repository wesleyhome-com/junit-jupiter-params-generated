import assert from 'node:assert/strict'
import { test } from 'node:test'
import { invocations, plainSource } from '../lib/demo.mjs'

const names = options =>
  invocations(options)
    .filter(({ number }) => number !== null)
    .map(({ number, values }) => `[${number}] ${values.map(({ value }) => value).join(' ')}`)

const PAIRS = [
  '[1] chrome windows en',
  '[2] chrome mac fr',
  '[3] chrome linux fr',
  '[4] firefox windows fr',
  '[5] firefox mac en',
  '[6] firefox linux en',
  '[7] safari windows fr',
  '[8] safari mac en',
  '[9] safari linux en'
]

const FILTERED_PAIRS = [
  '[1] chrome windows en',
  '[2] chrome mac fr',
  '[3] chrome linux en',
  '[4] firefox windows fr',
  '[5] firefox mac en',
  '[6] firefox linux fr',
  '[7] safari mac en',
  '[8] safari mac fr'
]

// These are the invocations 4.1.4 runs for the same tests.
test('every combination', () => {
  const all = names({ strategy: 'CARTESIAN', filtered: false })
  assert.equal(all.length, 18)
  assert.deepEqual(all.slice(0, 3), ['[1] chrome windows en', '[2] chrome windows fr', '[3] chrome mac en'])
})

test('every combination a filter accepts', () => {
  const accepted = names({ strategy: 'CARTESIAN', filtered: true })
  assert.equal(accepted.length, 14)
  assert.deepEqual(accepted.slice(-2), ['[13] safari mac en', '[14] safari mac fr'])
})

test('every pair', () => {
  assert.deepEqual(names({ strategy: 'PAIRWISE', filtered: false }), PAIRS)
})

test('every pair a filter accepts', () => {
  assert.deepEqual(names({ strategy: 'PAIRWISE', filtered: true }), FILTERED_PAIRS)
})

test('the source follows the options', () => {
  const kotlin = plainSource({ strategy: 'PAIRWISE', filtered: false, language: 'kotlin' })
  assert.match(kotlin, /^@GeneratedParametersTest\(strategy = PAIRWISE\)\nfun pageLoads\(/)
  assert.doesNotMatch(kotlin, /_filter/)
  const java = plainSource({ strategy: 'CARTESIAN', filtered: true, language: 'java' })
  assert.match(java, /^@GeneratedParametersTest\nvoid pageLoads\(/)
  assert.match(java, /@StringSource\(values = \{"en", "fr"}\)\n {4}String locale/)
  assert.match(java, /static boolean pageLoads_filter\(/)
})
