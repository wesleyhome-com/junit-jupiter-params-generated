package library

/** Already compiled when ValuesFromResolutionTest's sources are, as another module's fixtures are. */
fun libraryInts(): List<Int> = listOf(1)

object LibraryOwner {
    object Nested {
        fun ints(): List<Int> = listOf(2)
    }
}

private object PrivateLibraryOwner {
    @JvmStatic
    fun overloaded(count: Int): List<Int> = List(count) { it }

    fun overloaded(): List<Int> = listOf(5)
}
