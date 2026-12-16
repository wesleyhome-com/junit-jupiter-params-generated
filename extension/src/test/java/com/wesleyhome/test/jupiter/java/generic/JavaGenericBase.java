package com.wesleyhome.test.jupiter.java.generic;

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest;
import com.wesleyhome.test.jupiter.annotations.number.IntSource;

/** Driven by TypeParameterTest; not run directly. */
public abstract class JavaGenericBase<T> {

    @GeneratedParametersTest(name = "{arguments}")
    public void generatedT(@IntSource(values = {1, 2}) T value) {
    }
}
