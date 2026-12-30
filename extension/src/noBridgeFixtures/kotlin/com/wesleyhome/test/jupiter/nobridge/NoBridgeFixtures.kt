package com.wesleyhome.test.jupiter.nobridge

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest
import com.wesleyhome.test.jupiter.annotations.StringSource
import com.wesleyhome.test.jupiter.annotations.number.LongSource
import com.wesleyhome.test.jupiter.defaultimpls.Bodies

/** Compiled with `-jvm-default=no-compatibility`, as the message for an unclear bridge advises. */
interface NoBridgeContract<T> {
    @GeneratedParametersTest(name = "contract {arguments}")
    fun test(@StringSource(["a", "b"]) value: T) = Bodies.ran("contract", value)
}

interface NoBridgeOverride<T> : NoBridgeContract<T> {
    @GeneratedParametersTest(name = "override {arguments}")
    override fun test(@StringSource(["a", "b"]) value: T) = Bodies.ran("override", value)
}

class NoBridgeOverridden : NoBridgeOverride<String>

class NoBridgeOverloaded : NoBridgeContract<String> {
    @GeneratedParametersTest(name = "overload {arguments}")
    fun test(@LongSource([7]) value: Long) = Bodies.ran("overload", value)
}
