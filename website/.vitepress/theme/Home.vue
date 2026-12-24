<script setup>
import { ref } from 'vue'
import { data } from '../../lib/changelog.data.mjs'
import { longDate } from '../../lib/date.mjs'
import { LIBRARY_SETUP, PROCESSOR_SETUP } from '../../lib/links.mjs'
import CodeBox from './CodeBox.vue'
import Demo from './Demo.vue'

const { version, date, news } = data.latest
const tool = ref('gradle')

const gradleLibrary = `testImplementation("com.wesleyhome.test:junit-jupiter-params-generated:${version}")`
const gradleProcessor = `kspTest("com.wesleyhome.test:annotation-processor:${version}")`
const mavenLibrary = `<dependency>
    <groupId>com.wesleyhome.test</groupId>
    <artifactId>junit-jupiter-params-generated</artifactId>
    <version>${version}</version>
    <scope>test</scope>
</dependency>`
</script>

<template>
  <div class="wrap hero">
    <h1>Write one test.<br>Run every combination.</h1>
    <p>
      Say which values each parameter can take, right on the parameter. JUnit Jupiter runs the test with
      every combination of them, so there’s no provider method to write.
    </p>
    <div class="actions">
      <!-- With a target, the browser follows the link instead of VitePress, and moves the keyboard focus. -->
      <a class="primary" href="#install" target="_self">Add it to your build</a>
      <span class="needs">Java 17+, Kotlin 2.2+, JUnit 6.0.3+</span>
    </div>
    <p class="artifact">TestGamut’s artifact is <code>com.wesleyhome.test:junit-jupiter-params-generated</code>.</p>
  </div>

  <div class="wrap"><Demo /></div>

  <section class="wrap two">
    <div>
      <h2>Values for the types you test with</h2>
      <p>
        List the values, or give a range and a step. Both give the same values on every run, and each test’s
        name shows the ones it ran with.
      </p>
    </div>
    <div class="box">
      <table>
        <tbody>
          <tr>
            <th scope="row">Numbers</th>
            <td><code>@IntRangeSource</code>, <code>@IntSource</code>, and the same for <code>Long</code>,
              <code>Double</code> and <code>Float</code></td>
          </tr>
          <tr>
            <th scope="row">Dates and times</th>
            <td><code>@LocalDateRangeSource</code>, <code>@LocalDateSource</code>, and the same for
              <code>LocalDateTime</code>, <code>LocalTime</code> and <code>Instant</code></td>
          </tr>
          <tr><th scope="row">Text</th><td><code>@StringSource</code></td></tr>
          <tr><th scope="row">Booleans and enums</th><td>Every value, with no annotation</td></tr>
          <tr>
            <th scope="row">Your own types</th>
            <td><code>@ValuesFrom</code> takes them from a function and combines them like any other values</td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>

  <section class="wrap two">
    <div>
      <h2>Mistakes stop the build, not the test run</h2>
      <p>
        The optional annotation processor checks your annotations while the tests compile. It works for Kotlin
        and Java tests.
      </p>
    </div>
    <div>
      <div class="box">
        <pre tabindex="0"><code>@GeneratedParametersTest
fun discount(@IntRangeSource(min = <span class="err">10</span>, max = <span class="err">1</span>) percent: Int) {
}</code></pre>
      </div>
      <div class="box">
        <pre tabindex="0"><code class="err">e: [ksp] …/DiscountTest.kt:6: Min value [10] cannot be
greater than max value [1]</code></pre>
      </div>
    </div>
  </section>

  <section id="install" class="wrap two">
    <div>
      <h2>Add it to your build</h2>
      <p>The annotation processor is optional, and runs through KSP.</p>
      <div class="actions">
        <div class="seg" role="group" aria-label="Build tool">
          <button type="button" :aria-pressed="tool === 'gradle'" @click="tool = 'gradle'">Gradle</button>
          <button type="button" :aria-pressed="tool === 'maven'" @click="tool = 'maven'">Maven</button>
        </div>
      </div>
    </div>
    <div v-if="tool === 'gradle'">
      <CodeBox title="Library" :code="gradleLibrary" />
      <CodeBox title="Annotation processor" :code="gradleProcessor" />
      <p class="after">The annotation processor also needs the KSP plugin. <a :href="PROCESSOR_SETUP">See the Gradle setup</a>.</p>
    </div>
    <div v-else>
      <CodeBox title="Library" :code="mavenLibrary" />
      <p class="after">
        On Kotlin 2.2 or 2.3, also declare <code>kotlin-reflect</code> at your Kotlin version, unless Spring
        Boot manages it. <a :href="LIBRARY_SETUP">See the library setup</a>.
      </p>
      <p class="after">The annotation processor needs a third-party KSP plugin. <a :href="PROCESSOR_SETUP">See the Maven setup</a>.</p>
    </div>
  </section>

  <section class="wrap two">
    <div>
      <h2>New in {{ version }}</h2>
      <p>Released {{ longDate(date) }}.</p>
      <div class="actions"><a :href="`/releases/#v${version}`">All release notes</a></div>
    </div>
    <ul class="notes">
      <li v-for="{ title, text } in news" :key="title">
        <strong v-html="title"></strong>
        <span v-if="text" v-html="text"></span>
      </li>
    </ul>
  </section>
</template>
