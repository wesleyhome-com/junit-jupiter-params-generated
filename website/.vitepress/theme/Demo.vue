<script setup>
import { computed, reactive } from 'vue'
import { invocations, source } from '../../lib/demo.mjs'

const options = reactive({ strategy: 'CARTESIAN', filtered: false, language: 'kotlin' })
const code = computed(() => source(options))
const all = computed(() => invocations(options))
const running = computed(() => all.value.filter(({ number }) => number !== null).length)
</script>

<template>
  <div class="demo">
    <div class="bar">
      <div class="seg" role="group" aria-label="Strategy">
        <button
          type="button"
          :aria-pressed="options.strategy === 'CARTESIAN'"
          @click="options.strategy = 'CARTESIAN'"
        >Every combination</button>
        <button
          type="button"
          :aria-pressed="options.strategy === 'PAIRWISE'"
          @click="options.strategy = 'PAIRWISE'"
        >Every pair</button>
      </div>
      <label><input v-model="options.filtered" type="checkbox" autocomplete="off"> Safari only on Mac</label>
      <div class="seg lang" role="group" aria-label="Language">
        <button type="button" :aria-pressed="options.language === 'kotlin'" @click="options.language = 'kotlin'">
          Kotlin
        </button>
        <button type="button" :aria-pressed="options.language === 'java'" @click="options.language = 'java'">
          Java
        </button>
      </div>
    </div>

    <div class="split">
      <div class="src">
        <pre tabindex="0"><code><span
          v-for="({ text, parameter }, index) in code"
          :key="index"
          :class="parameter === undefined ? null : `p${parameter + 1}`"
        >{{ text }}</span></code></pre>
      </div>
      <div class="runs">
        <p class="count" aria-live="polite">
          <strong>{{ running }} tests run</strong> out of {{ all.length }} possible combinations
        </p>
        <ul class="cases">
          <li v-for="({ number, values }, row) in all" :key="row" :class="{ off: number === null }">
            <span class="n">{{ number === null ? '' : `[${number}]` }}</span>
            <span v-if="number === null" class="hidden">Not run: </span>
            <span v-for="({ name, value }, index) in values" :key="name">{{ index > 0 ? ', ' : '' }}{{ name }}=<b
              :class="`p${index + 1}`">{{ value }}</b></span>
          </li>
        </ul>
      </div>
    </div>

    <div class="why">
      <p>
        <template v-if="options.strategy === 'PAIRWISE'">
          Every two values that can occur together are still tested together, in fewer runs. A bug that
          needs three particular values at once can slip through.
        </template>
        <template v-else>
          Three browsers, three systems and two languages make 18 combinations from one test function.
          For a test with many parameters, try “Every pair”.
        </template>
        <template v-if="options.filtered">
          The filter removes combinations that can’t happen before any test runs.
        </template>
        <template v-if="options.language === 'java'">
          In Java, test names show the parameters’ names if you compile with <code>-parameters</code>.
        </template>
      </p>
    </div>
  </div>
</template>
