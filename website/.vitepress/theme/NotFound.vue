<script setup>
import { onMounted, ref } from 'vue'

const searching = ref(true)

// The API docs used to be at the root as well, so an unknown address may be a page of theirs.
onMounted(async () => {
  const { pathname, search, hash } = window.location
  if (!/^\/(latest|snapshot|v)\//.test(pathname)) {
    const moved = `/latest${pathname}`
    const found = await fetch(moved, { method: 'HEAD' }).then(({ ok }) => ok, () => false)
    if (found) {
      window.location.replace(moved + search + hash)
      return
    }
  }
  searching.value = false
})
</script>

<template>
  <div class="wrap page" aria-live="polite">
    <template v-if="searching">
      <h1>Looking for this page</h1>
      <p>API pages have moved to <a href="/latest/" target="_self">the API docs</a>.</p>
    </template>
    <template v-else>
      <h1>Page not found</h1>
      <p>
        Nothing is at this address. Try <a href="/">the home page</a> or
        <a href="/latest/" target="_self">the API docs</a>.
      </p>
    </template>
  </div>
</template>
