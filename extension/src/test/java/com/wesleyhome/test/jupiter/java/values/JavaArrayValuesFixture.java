package com.wesleyhome.test.jupiter.java.values;

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest;
import com.wesleyhome.test.jupiter.annotations.ValuesFrom;

import java.util.List;

/** Array parameters of a Java test. {@code ArrayValuesFromTest} runs it. */
public class JavaArrayValuesFixture {

    static List<Integer[]> ints() {
        return List.<Integer[]>of(new Integer[]{1});
    }

    @GeneratedParametersTest(name = "{arguments}")
    void numbers(@ValuesFrom("ints") Number[] value) {
    }

    @GeneratedParametersTest(name = "{arguments}")
    <T extends Number> void generic(@ValuesFrom("ints") T[] value) {
    }

    @GeneratedParametersTest
    void strings(@ValuesFrom("ints") String[] value) {
    }

    public abstract static class Contract<E> {
        @GeneratedParametersTest(name = "{arguments}")
        public void ofTheClass(@ValuesFrom("ints") E[] value) {
        }

        static List<Integer[]> ints() {
            return JavaArrayValuesFixture.ints();
        }
    }

    public static class OfNumbers extends Contract<Number> {
    }

    public static class OfStrings extends Contract<String> {
    }
}
