@file:JvmName("LibraryMerged")
@file:JvmMultifileClass

package library

fun mergedLibraryInts(): List<Int> = listOf(3)

fun countedLibraryInts(count: Int): List<Int> = List(count) { it }
