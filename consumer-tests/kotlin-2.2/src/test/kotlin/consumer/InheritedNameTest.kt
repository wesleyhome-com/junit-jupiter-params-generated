package consumer

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.StringSource
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals

interface NameContract<T> {

    fun record(name: T)

    @GeneratedParametersTest(name = "{arguments}")
    fun inherited(@StringSource(["Ada", "Grace"]) name: T) {
        record(name)
    }
}

/** JUnit finds only the bridge `inherited(String)` that Kotlin 2.2 adds here. */
class InheritedNameTest : NameContract<String> {

    override fun record(name: String) {
        names += name
    }

    companion object {
        private val names = mutableListOf<String>()

        @JvmStatic
        fun inherited_filter(name: String): Boolean = name.length > 3

        @AfterAll
        @JvmStatic
        fun theAcceptedNameRanOnce() {
            assertEquals(listOf("Grace"), names)
        }
    }
}
