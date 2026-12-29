package examples

import assertk.assertThat
import assertk.assertions.isBetween
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThanOrEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isTrue
import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.GenerationStrategy.PAIRWISE
import com.wesleyhome.test.jupiter.annotations.StringSource
import com.wesleyhome.test.jupiter.annotations.ValuesFrom
import com.wesleyhome.test.jupiter.annotations.WithNull
import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.annotations.number.IntRangeSource
import com.wesleyhome.test.jupiter.annotations.number.IntSource
import com.wesleyhome.test.jupiter.annotations.number.LongSource
import com.wesleyhome.test.jupiter.provider.AbstractAnnotatedParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestParameter
import java.time.LocalDate
import java.util.LinkedList
import java.util.Queue
import java.util.UUID

/** Filters run before the test instance exists, so they are static or live in a companion object. */
class Filtering {

    /**
     * A method named after its test filters that test without being declared anywhere.
     *
     * This will generate 10 tests. Six of the sixteen combinations have `minPrice` above `maxPrice`
     * and are never generated, rather than being generated and skipped inside the test.
     */
    @GeneratedParametersTest(name = "{arguments}")
    fun priceRange(
        @IntRangeSource(min = 1, max = 4) minPrice: Int,
        @IntRangeSource(min = 1, max = 4) maxPrice: Int
    ) {
        assertThat(minPrice).isBetween(1, maxPrice)
    }

    /**
     * Several rules for one test, each naming only the parameters it is about. A combination runs
     * only if every rule accepts it, so rules stay small instead of one predicate knowing everything.
     *
     * This will generate 17 tests from the twenty-four combinations.
     */
    @GeneratedParametersTest(name = "{arguments}")
    fun discount(
        @IntRangeSource(min = 1, max = 4) quantity: Int,
        @IntRangeSource(min = 0, max = 50, increment = 25) percentOff: Int,
        @StringSource(["standard", "member"]) tier: String
    ) {
        assertThat(quantity).isBetween(1, 4)
    }

    companion object {

        @JvmStatic
        fun priceRange_filter(minPrice: Int, maxPrice: Int): Boolean = minPrice <= maxPrice

        @JvmStatic
        fun discount_filter_bulkOnly(quantity: Int, percentOff: Int): Boolean =
            percentOff == 0 || quantity > 1

        @JvmStatic
        fun discount_filter_membersOnly(percentOff: Int, tier: String): Boolean =
            percentOff <= 25 || tier == "member"
    }
}

/**
 * Pairwise runs enough combinations that every pair of parameters appears with every pair of their
 * values. It gives up combinations needing three or more specific values at once.
 */
class Pairwise {

    /**
     * This will generate 9 tests from the eighteen combinations, still covering every browser with
     * every operating system, every browser with every locale, and every operating system with every
     * locale.
     */
    @GeneratedParametersTest(name = "{arguments}", strategy = PAIRWISE)
    fun rendersEverywhere(
        @StringSource(["chrome", "firefox", "safari"]) browser: String,
        @StringSource(["windows", "mac", "linux"]) os: String,
        @StringSource(["en", "fr"]) locale: String
    ) {
        assertThat(browser).isNotNull()
    }

    /**
     * Pairwise and a filter together. Safari only exists on mac, so `safari + windows` is not a pair
     * any combination can contain and is not demanded; `safari + mac` is reachable and is still
     * guaranteed to appear.
     *
     * The pairs to cover come from the combinations the filter accepts. Building a covering array
     * first and filtering it afterwards would drop whichever rows happened to carry a reachable pair
     * and quietly stop honouring the guarantee.
     *
     * This will generate 8 tests from the fourteen combinations the filter accepts.
     */
    @GeneratedParametersTest(name = "{arguments}", strategy = PAIRWISE)
    fun rendersOnSupportedPlatforms(
        @StringSource(["chrome", "firefox", "safari"]) browser: String,
        @StringSource(["windows", "mac", "linux"]) os: String,
        @StringSource(["en", "fr"]) locale: String
    ) {
        assertThat(browser).isNotNull()
    }

    companion object {

        @JvmStatic
        fun rendersOnSupportedPlatforms_filter(browser: String, os: String): Boolean =
            browser != "safari" || os == "mac"
    }
}

/** `@WithNull` adds a null case, and reads the same from Kotlin and from Java. */
class NullValues {

    /** This will generate 3 tests with the values "ada", "grace" and null */
    @GeneratedParametersTest(name = "{arguments}")
    fun handlesMissingName(@StringSource(["ada", "grace"]) @WithNull name: String?) {
        assertThat(name?.length ?: 0).isBetween(0, 10)
    }
}

/**
 * A value class takes its values from any source for the type it wraps, built through its
 * constructor so its `init` checks run.
 */
class ValueClasses {

    @JvmInline
    value class Money(val cents: Long) {
        init {
            require(cents >= 0) { "cents must be >= 0" }
        }
    }

    @JvmInline
    value class HouseholdId(val value: UUID)

    @Target(AnnotationTarget.VALUE_PARAMETER)
    @Retention(AnnotationRetention.RUNTIME)
    @SourceProvider(HouseholdIdSourceDataProvider::class)
    annotation class HouseholdIdSource

    /** No built-in source covers UUID, so this provider produces the value class directly. */
    class HouseholdIdSourceDataProvider : AbstractAnnotatedParameterDataProvider<HouseholdId, HouseholdIdSource>() {
        override fun createParameterOptionsData(testParameter: TestParameter): List<HouseholdId> =
            listOf(HouseholdId(UUID.fromString("00000000-0000-0000-0000-000000000001")))
    }

    /** This will generate 6 tests: Money(cents=0), Money(cents=1) and Money(cents=250), each with quantity 1 and 2 */
    @GeneratedParametersTest(name = "{arguments}")
    fun formatsAmounts(@LongSource([0, 1, 250]) amount: Money, @IntSource([1, 2]) quantity: Int) {
        assertThat(amount.cents * quantity).isGreaterThanOrEqualTo(0L)
    }

    /** This will generate 2 tests with the values Money(cents=5) and null */
    @GeneratedParametersTest(name = "{arguments}")
    fun handlesMissingAmount(@LongSource([5]) @WithNull amount: Money?) {
        assertThat(amount?.cents ?: 0L).isGreaterThanOrEqualTo(0L)
    }

    /** This will generate 1 test with the HouseholdId the custom provider creates */
    @GeneratedParametersTest(name = "{arguments}")
    fun loadsHousehold(@HouseholdIdSource id: HouseholdId) {
        assertThat(id.value).isNotNull()
    }

    /**
     * This will generate 2 tests with the values Money(cents=1) and Money(cents=250)
     * Money(cents=0) is filtered out: the filter declares the value class, not the Long it wraps
     */
    @GeneratedParametersTest(name = "{arguments}")
    fun chargesCustomer(@LongSource([0, 1, 250]) amount: Money) {
        assertThat(amount.cents).isGreaterThanOrEqualTo(1L)
    }

    companion object {

        @JvmStatic
        fun chargesCustomer_filter(amount: Money): Boolean = amount.cents > 0
    }
}

/** A test in a generic interface runs in each class that implements it, with that class's type for `T`. */
interface QueueContract<T> {

    val queue: Queue<T>

    /** This will generate 2 tests with the values "ada" and "grace" */
    @GeneratedParametersTest(name = "{arguments}")
    fun returnsWhatWasAdded(@StringSource(["ada", "grace"]) element: T) {
        queue.add(element)
        assertThat(queue.remove()).isEqualTo(element)
    }
}

class LinkedListTest : QueueContract<String> {
    override val queue = LinkedList<String>()
}

/**
 * `@ValuesFrom` takes a parameter's values from a function, for types no annotation can spell out.
 * The function has to be callable before the test instance exists, so it is static or lives in an
 * object or a companion object.
 */
class ValuesFrom {

    /** This will generate 9 tests, one for every ordered pair of the three ranges */
    @GeneratedParametersTest(name = "{arguments}")
    fun overlapsIsSymmetric(@ValuesFrom("ranges") a: DateRange, @ValuesFrom("ranges") b: DateRange) {
        assertThat(a.overlaps(b)).isEqualTo(b.overlaps(a))
    }

    /**
     * This will generate 1 test with the range in SharedRanges
     * A function on an object, named with its class, can be shared between test classes
     */
    @GeneratedParametersTest(name = "{arguments}")
    fun overlapsItself(@ValuesFrom("examples.SharedRanges#ranges") range: DateRange) {
        assertThat(range.overlaps(range)).isTrue()
    }

    /**
     * This will generate 2 tests with the arrays [1, 2] and [3]
     * Arrays fit as they do in Kotlin: Array<Int> for Array<out Number>, but not for Array<Number>
     */
    @GeneratedParametersTest(name = "{arguments}")
    fun addsNumbers(@ValuesFrom("intArrays") numbers: Array<out Number>) {
        assertThat(numbers.sumOf { it.toInt() }).isEqualTo(3)
    }

    companion object {

        @JvmStatic
        fun ranges(): List<DateRange> = listOf(
            DateRange(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31)),
            DateRange(LocalDate.of(2024, 1, 15), LocalDate.of(2024, 2, 15)),
            DateRange(LocalDate.of(2024, 3, 1), LocalDate.of(2024, 3, 31))
        )

        @JvmStatic
        fun intArrays(): List<Array<Int>> = listOf(arrayOf(1, 2), arrayOf(3))
    }
}

data class DateRange(val start: LocalDate, val endInclusive: LocalDate) {
    fun overlaps(other: DateRange): Boolean = start <= other.endInclusive && other.start <= endInclusive
}

object SharedRanges {
    fun ranges(): List<DateRange> = listOf(DateRange(LocalDate.of(2024, 6, 1), LocalDate.of(2024, 6, 30)))
}
