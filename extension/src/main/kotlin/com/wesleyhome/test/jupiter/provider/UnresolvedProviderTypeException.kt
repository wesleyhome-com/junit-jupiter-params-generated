package com.wesleyhome.test.jupiter.provider

import com.wesleyhome.test.jupiter.resolveTypeArgument
import kotlin.reflect.KClass

/** The provider doesn't know its annotation, so whoever asked it names both. */
internal class UnresolvedProviderTypeException(cause: IllegalStateException) : IllegalStateException(cause.message, cause)

internal fun <T : Any> ParameterDataProvider<*>.typeArgument(declaringClass: Class<*>, index: Int): KClass<T> =
    try {
        resolveTypeArgument(declaringClass, index)
    } catch (e: IllegalStateException) {
        throw UnresolvedProviderTypeException(e)
    }
