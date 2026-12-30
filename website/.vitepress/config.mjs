import { defineConfig } from 'vitepress'

export default defineConfig({
  title: 'TestGamut',
  titleTemplate: ':title | TestGamut',
  description:
    "With TestGamut, you annotate a test's parameters and JUnit runs every combination of their values. For Kotlin and Java.",
  lang: 'en',
  head: [['link', { rel: 'icon', type: 'image/svg+xml', href: '/favicon.svg' }]]
})
