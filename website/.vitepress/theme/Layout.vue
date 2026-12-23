<script setup>
import { computed, onMounted, ref } from 'vue'
import { useData } from 'vitepress'
import { data } from '../../lib/changelog.data.mjs'
import { README, REPOSITORY } from '../../lib/links.mjs'
import Home from './Home.vue'
import NotFound from './NotFound.vue'
import Releases from './Releases.vue'

const { frontmatter, isDark, page } = useData()

// The server renders the light page, so the button can only follow the reader's theme once mounted.
const mounted = ref(false)
onMounted(() => (mounted.value = true))
const otherTheme = computed(() => (mounted.value && isDark.value ? 'Light' : 'Dark'))
</script>

<template>
  <header>
    <div class="wrap">
      <a class="brand" href="/">junit-jupiter-params-generated</a>
      <nav aria-label="Main">
        <a :href="README">Guide</a>
        <a href="/latest/" target="_self">API docs</a>
        <a href="/releases/">Releases</a>
        <a :href="REPOSITORY">GitHub</a>
      </nav>
      <button class="theme" type="button" :aria-label="`${otherTheme} theme`" @click="isDark = !isDark">
        {{ otherTheme }}
      </button>
    </div>
  </header>

  <main>
    <NotFound v-if="page.isNotFound" />
    <Home v-else-if="frontmatter.layout === 'home'" />
    <Releases v-else-if="frontmatter.layout === 'releases'" />
    <div v-else class="wrap prose"><Content /></div>
  </main>

  <footer>
    <div class="wrap">
      <a href="/latest/" target="_self">API docs for {{ data.latest.version }}</a>
      <a href="/snapshot/" target="_self">Next version's API docs</a>
      <a :href="`${REPOSITORY}/issues`">Report a problem</a>
    </div>
  </footer>
</template>
