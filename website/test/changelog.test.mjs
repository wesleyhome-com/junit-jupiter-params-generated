import assert from 'node:assert/strict'
import { test } from 'node:test'
import { latestRelease, parseChangelog } from '../lib/changelog.mjs'

const changelog = (...versions) => `# Changelog

Intro.

## [Unreleased]

${versions.join('\n\n')}

## Earlier versions

See the tags.

[Unreleased]: https://example.com/compare/v2.0.0...HEAD
[2.0.0]: https://example.com/compare/v1.0.0...v2.0.0
`

const only = body => parseChangelog(changelog(`## [2.0.0] - 2026-01-02\n\n${body}`)).versions[0]
const fixed = entries => only(`### Fixed\n\n${entries}`)

test('reads each version and leaves out [Unreleased]', () => {
  const text = changelog('## [2.0.0] - 2026-01-02\n\n### Fixed\n\n- Two', '## [1.0.0] - 2025-01-02\n\n### Added\n\n- One')
  const { versions, earlier } = parseChangelog(text.replace('## [Unreleased]\n', '## [Unreleased]\n\n### Fixed\n\n- Secret\n'))

  assert.deepEqual(versions.map(({ version, date }) => [version, date]), [['2.0.0', '2026-01-02'], ['1.0.0', '2025-01-02']])
  assert.equal(versions[0].compare, 'https://example.com/compare/v1.0.0...v2.0.0')
  assert.equal(versions[1].compare, null)
  assert.equal(versions[0].sections[0].title, 'Fixed')
  assert.match(earlier, /See the tags/)
  assert.doesNotMatch(JSON.stringify(versions) + earlier, /Secret|example\.com\/compare\/v2/)
})

test('reads a file with Windows line endings', () => {
  const { versions } = parseChangelog(changelog('## [2.0.0] - 2026-01-02\n\n### Fixed\n\n- **One.** Two').replace(/\n/g, '\r\n'))
  assert.deepEqual(versions[0].news, [{ title: 'One', text: '' }])
})

test('escapes text that looks like a tag, inside and outside code', () => {
  const { html } = fixed('- A `List<T>`, a <T> and a <script>alert(1)</script> with {{ braces }}').sections[0]
  assert.match(html, /<code>List&lt;T&gt;<\/code>, a &lt;T&gt; and a &lt;script&gt;/)
  assert.match(html, /\{\{ braces \}\}/)
})

test('links issue numbers, but not in code, links or other words', () => {
  const { html } = fixed('- (#12), #13. `#14` [see #15](https://example.com) a#16 Fixtures #ranges').sections[0]
  assert.deepEqual([...html.matchAll(/issues\/(\d+)/g)].map(([, number]) => number), ['12', '13'])
})

test('links addresses, but not file names', () => {
  const { html } = fixed('- https://example.com/a and README.md and java.io').sections[0]
  assert.deepEqual([...html.matchAll(/href="([^"]+)"/g)].map(([, href]) => href), ['https://example.com/a'])
})

test('uses the Highlights as news', () => {
  const { news, sections } = only('### Highlights\n\n- **Use `a`.** Not b (#3).\n- **Two**\n\n### Fixed\n\n- **Three.** Four')
  assert.equal(news[0].title, 'Use <code>a</code>')
  assert.match(news[0].text, /^Not b \(<a href="[^"]+\/issues\/3"/)
  assert.deepEqual(news[1], { title: 'Two', text: '' })
  assert.equal(news.length, 2)
  assert.deepEqual(sections.map(({ title }) => title), ['Highlights', 'Fixed'])
})

test('without Highlights, uses the bold titles of the first four top-level entries', () => {
  const { news } = only(
    '### Upgrade notes\n\n- **A.** x\n  - **Nested.** y\n\n### Fixed\n\n- plain\n- **B** (#1). x\n- **C.** x\n- **D.** x\n- **E.** x'
  )
  assert.deepEqual(news.map(({ title }) => title), ['A', 'B', 'C', 'D'])
  assert.ok(news.every(({ text }) => text === ''))
})

test('a version without bold titles has no news', () => {
  assert.deepEqual(fixed('- plain').news, [])
})

for (const [name, text, message] of [
  ['a version without a date', changelog('## [2.0.0]\n\n### Fixed\n\n- One'), /expected "## \[<version>] - <yyyy-mm-dd>"/],
  ['an unknown section', changelog('## [2.0.0] - 2026-01-02\n\n### Fixes\n\n- One'), /has a section "Fixes"/],
  ['text outside a section', changelog('## [2.0.0] - 2026-01-02\n\n- One'), /text before its first/],
  ['a version twice', changelog(...Array(2).fill('## [2.0.0] - 2026-01-02\n\n### Fixed\n\n- One')), /two sections for \[2\.0\.0]/],
  ['no [Unreleased]', changelog().replace('## [Unreleased]', ''), /no "## \[Unreleased]"/],
  ['a mistake in [Unreleased]', changelog('### Fixes\n\n- One'), /\[Unreleased] has a section "Fixes"/],
  ['five highlights', changelog(`### Highlights\n\n${'- **A.** b\n'.repeat(5)}`), /one to four bullets/],
  ['a highlight without a title', changelog('### Highlights\n\n- A'), /one to four bullets/],
  ['empty highlights', changelog('### Highlights'), /one to four bullets/]
]) {
  test(`refuses ${name}`, () => assert.throws(() => parseChangelog(text), message))
}

const releases = (...versions) => versions.map(version => ({ version }))

test('the latest release is the newest that is not a pre-release', () => {
  assert.equal(latestRelease(releases('4.2.0-RC1', '4.10.0', '4.9.1')).version, '4.10.0')
  assert.equal(latestRelease(releases('4.1.5', '5.0.0', '4.1.6')).version, '5.0.0')
})

test('the latest release has published docs', () => {
  const versions = releases('4.1.5', '4.1.4', '4.1.3')
  assert.equal(latestRelease(versions, ['4.1.4', '4.1.3']).version, '4.1.4')
  assert.throws(() => latestRelease(versions, []), /no release whose docs are published/)
})
