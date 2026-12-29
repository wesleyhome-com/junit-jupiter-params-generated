package com.wesleyhome.test.jupiter.generator.otherpackage

import com.wesleyhome.test.jupiter.annotations.ext.SourceProvider
import com.wesleyhome.test.jupiter.provider.AbstractParameterDataProvider
import com.wesleyhome.test.jupiter.provider.TestParameter

/** In a package of their own, as a test's providers are, so the extension can't reach them without overriding access. */
private object PrivateObjectProvider : AbstractParameterDataProvider<Int>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(7)
}

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(PrivateObjectProvider::class)
annotation class PrivateObjectSource

private object ObjectWithInstanceMember : FixedValueProvider(36) {
    const val INSTANCE: String = "not the object"
}

@Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(ObjectWithInstanceMember::class)
annotation class ObjectWithInstanceMemberSource

class PrivateObjectHolder {
    private object NestedProvider : AbstractParameterDataProvider<Int>() {
        override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(12)
    }

    @Target(AnnotationTarget.VALUE_PARAMETER) @Retention(AnnotationRetention.RUNTIME) @SourceProvider(NestedProvider::class)
    annotation class Source
}

class OtherPackagePrivateConstructorProvider private constructor() : AbstractParameterDataProvider<Int>() {
    override fun createParameterOptionsData(testParameter: TestParameter): List<Int> = listOf(10)
}

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@SourceProvider(OtherPackagePrivateConstructorProvider::class)
annotation class OtherPackagePrivateConstructorSource
