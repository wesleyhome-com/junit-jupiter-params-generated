package consumer

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.number.LongSource
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals

interface PriceContract<T> {

    fun record(price: T)

    @GeneratedParametersTest(name = "{arguments}")
    fun inherited(@LongSource([100, 250]) price: T) {
        record(price)
    }
}

/** The bridge runs the inherited test, and Kotlin 2.2 doesn't name its parameter `price` in the class file. */
class InheritedPriceTest : PriceContract<Cents> {

    override fun record(price: Cents) {
        prices += price
    }

    companion object {
        private val prices = mutableListOf<Cents>()

        @JvmStatic
        fun inherited_filter(price: Cents): Boolean = price.value > 100

        @AfterAll
        @JvmStatic
        fun theAcceptedPriceRanOnce() {
            assertEquals(listOf(Cents(250)), prices)
        }
    }
}
