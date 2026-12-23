export const parameters = [
  { name: 'browser', values: ['chrome', 'firefox', 'safari'] },
  { name: 'os', values: ['windows', 'mac', 'linux'] },
  { name: 'locale', values: ['en', 'fr'] }
]

const SAFARI = 2
const MAC = 1

/** Value indices per parameter, in the library's order: the right-most parameter changes fastest. */
export const combinations = parameters.reduce(
  (rows, { values }) => rows.flatMap(row => values.map((_, index) => [...row, index])),
  [[]]
)

const pairsOf = row =>
  row.flatMap((value, a) => row.slice(a + 1).map((other, offset) => `${a}:${value} ${a + 1 + offset}:${other}`))

/** The selection PairwiseCovering.kt makes: greedy in generation order, ties to the lower index. */
function pairwise(rows) {
  const uncovered = new Set(rows.flatMap(pairsOf))
  const chosen = new Set()
  while (uncovered.size > 0) {
    let best
    let bestCount = 0
    for (const row of rows) {
      const count = pairsOf(row).filter(pair => uncovered.has(pair)).length
      if (count > bestCount) {
        bestCount = count
        best = row
      }
    }
    pairsOf(best).forEach(pair => uncovered.delete(pair))
    chosen.add(best)
  }
  return chosen
}

/** Every combination in order, numbered as JUnit numbers it if it runs. */
export function invocations({ strategy, filtered }) {
  const accepted = combinations.filter(([browser, os]) => !filtered || browser !== SAFARI || os === MAC)
  const chosen = strategy === 'PAIRWISE' ? pairwise(accepted) : new Set(accepted)
  let number = 0
  return combinations.map(row => ({
    number: chosen.has(row) ? ++number : null,
    values: row.map((value, index) => ({ name: parameters[index].name, value: parameters[index].values[value] }))
  }))
}

/** The test's source. «browser» marks a parameter's name, for coloring. */
function markedSource({ strategy, filtered, language }) {
  const java = language === 'java'
  const list = values => values.map(value => `"${value}"`).join(', ')
  const declared = parameters.map(({ name, values }) =>
    java
      ? `    @StringSource(values = {${list(values)}})\n    String «${name}»`
      : `    @StringSource([${list(values)}])\n    «${name}»: String`
  )
  const test = [
    `@GeneratedParametersTest${strategy === 'PAIRWISE' ? '(strategy = PAIRWISE)' : ''}`,
    `${java ? 'void' : 'fun'} pageLoads(`,
    declared.join(',\n'),
    ') {',
    '    // your assertions',
    '}'
  ]
  const filter = java
    ? [
        '',
        'static boolean pageLoads_filter(',
        '    String «browser», String «os»',
        ') {',
        '    return !«browser».equals("safari")',
        '        || «os».equals("mac");',
        '}'
      ]
    : [
        '',
        'companion object {',
        '    @JvmStatic',
        '    fun pageLoads_filter(«browser»: String, «os»: String) =',
        '        «browser» != "safari" || «os» == "mac"',
        '}'
      ]
  return [...test, ...(filtered ? filter : [])].join('\n')
}

/** The source in pieces; `parameter` is the index of the parameter a piece names. */
export function source(options) {
  return markedSource(options)
    .split(/«(\w+)»/)
    .map((text, index) =>
      index % 2 === 1 ? { text, parameter: parameters.findIndex(({ name }) => name === text) } : { text }
    )
    .filter(({ text }) => text !== '')
}

export const plainSource = options => source(options).map(({ text }) => text).join('')
