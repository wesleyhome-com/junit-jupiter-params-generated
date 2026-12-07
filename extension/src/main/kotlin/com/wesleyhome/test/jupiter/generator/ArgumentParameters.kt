package com.wesleyhome.test.jupiter.generator

import java.math.BigInteger
import java.util.stream.LongStream
import java.util.stream.Stream

internal class ArgumentParameters(private val options: List<List<Any?>>) : Iterable<Array<Any?>> {

    val totalPermutations: Long = totalPermutations(options.map { it.size.toBigInteger() })

    /** Right-most parameter advances every invocation, left-most only after a full sweep of the rest. */
    private val strides: LongArray = LongArray(options.size).also { strides ->
        var stride = 1L
        for (i in options.indices.reversed()) {
            strides[i] = stride
            stride = try {
                Math.multiplyExact(stride, options[i].size.toLong())
            } catch (_: ArithmeticException) {
                Long.MAX_VALUE
            }
        }
    }

    val parameterCount: Int get() = options.size

    fun optionCount(parameter: Int): Int = options[parameter].size

    /** Which value each parameter takes, by position in its own option list, into a reused buffer. */
    fun indicesInto(permutation: Long, into: IntArray) {
        for (i in options.indices) {
            into[i] = ((permutation / strides[i]) % options[i].size).toInt()
        }
    }

    fun valuesAt(permutation: Long): Array<Any?> {
        val values = arrayOfNulls<Any?>(options.size)
        for (i in options.indices) {
            val option = options[i]
            values[i] = option[((permutation / strides[i]) % option.size).toInt()]
        }
        return values
    }

    fun stream(): Stream<Array<Any?>> = LongStream.range(0, totalPermutations).mapToObj(::valuesAt)

    override fun iterator(): Iterator<Array<Any?>> = object : Iterator<Array<Any?>> {
        private var next = 0L
        override fun hasNext(): Boolean = next < totalPermutations
        override fun next(): Array<Any?> = valuesAt(next++)
    }

    companion object {
        private val LONG_MAX: BigInteger = Long.MAX_VALUE.toBigInteger()

        /**
         * The product of [counts], or [Long.MAX_VALUE] once the product, taken in order, has passed
         * what a `Long` holds, even if a later count is zero.
         */
        fun totalPermutations(counts: List<BigInteger>): Long {
            var total = BigInteger.ONE
            for (count in counts) {
                total *= count
                if (total > LONG_MAX) return Long.MAX_VALUE
            }
            return total.toLong()
        }
    }
}
