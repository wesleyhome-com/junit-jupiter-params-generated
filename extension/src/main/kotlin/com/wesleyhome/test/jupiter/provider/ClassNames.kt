package com.wesleyhome.test.jupiter.provider

import kotlin.reflect.KClass

/** What a message calls this class: an anonymous one has no name, so it's named after what it extends or implements. */
internal fun KClass<*>.nameInMessages(): String {
    simpleName?.let { return it }
    val superclass = java.superclass
    val supertype = if (superclass == Any::class.java) java.interfaces.firstOrNull() ?: superclass else superclass
    return "anonymous ${supertype.kotlin.simpleName}"
}
