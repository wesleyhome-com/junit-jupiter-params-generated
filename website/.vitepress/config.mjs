import { defineConfig } from 'vitepress'

export default defineConfig({
  title: 'junit-jupiter-params-generated',
  titleTemplate: ':title | junit-jupiter-params-generated',
  description:
    "Annotate a test's parameters and JUnit runs every combination of their values. For Kotlin and Java.",
  lang: 'en',
  head: [['link', { rel: 'icon', type: 'image/svg+xml', href: '/favicon.svg' }]]
})
