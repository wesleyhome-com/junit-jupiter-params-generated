import fs from 'node:fs'
import { fileURLToPath } from 'node:url'
import { latestRelease, parseChangelog } from './changelog.mjs'

const file = fileURLToPath(new URL('../../CHANGELOG.md', import.meta.url))

export default {
  watch: [file],
  load() {
    const { versions, earlier } = parseChangelog(fs.readFileSync(file, 'utf8'))
    // build-pages-site.sh lists the versions whose docs are on the site. Other builds count them all.
    const published = process.env.PUBLISHED_VERSIONS?.split(/\s+/).filter(Boolean) ?? null
    const { version, date, news } = latestRelease(versions, published)
    return {
      latest: { version, date, news },
      earlier,
      versions: versions.map(({ news: _, ...release }) => ({
        ...release,
        hasDocs: published?.includes(release.version) ?? true
      }))
    }
  }
}
