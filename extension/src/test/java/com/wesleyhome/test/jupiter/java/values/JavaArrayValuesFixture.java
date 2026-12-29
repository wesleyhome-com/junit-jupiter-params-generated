package com.wesleyhome.test.jupiter.java.values;

import com.wesleyhome.test.jupiter.annotations.GeneratedParametersTest;
import com.wesleyhome.test.jupiter.annotations.ValuesFrom;

import java.util.ArrayList;
import java.util.List;

/** Array parameters of a Java test. {@code ArrayValuesFromTest} runs it. */
public class JavaArrayValuesFixture {

    static List<Integer[]> ints() {
        return List.<Integer[]>of(new Integer[]{1});
    }

    @SuppressWarnings("unchecked")
    static List<ArrayList<Integer>[]> arrayLists() {
        return List.<ArrayList<Integer>[]>of(new ArrayList[]{new ArrayList<>(List.of(1))});
    }

    @SuppressWarnings("unchecked")
    static List<ArrayList<ArrayList<Integer>>[]> listsOfArrayLists() {
        return List.<ArrayList<ArrayList<Integer>>[]>of(new ArrayList[]{new ArrayList<>()});
    }

    @SuppressWarnings("unchecked")
    static List<List<Integer>[]> lists() {
        return List.<List<Integer>[]>of(new List[]{List.of(1)});
    }

    @GeneratedParametersTest
    void listsOfNumbers(@ValuesFrom("arrayLists") List<Number>[] value) {
    }

    @GeneratedParametersTest
    <L extends List<Number>> void listsWithinABound(@ValuesFrom("arrayLists") L[] value) {
    }

    @GeneratedParametersTest
    void listsOfListsOfNumbers(@ValuesFrom("listsOfArrayLists") List<? extends List<Number>>[] value) {
    }

    @GeneratedParametersTest
    void listsOfSuperStrings(@ValuesFrom("arrayLists") List<? super String>[] value) {
    }

    @GeneratedParametersTest(name = "{arguments}")
    void listsOfSomeNumbers(@ValuesFrom("arrayLists") List<? extends Number>[] value) {
    }

    @GeneratedParametersTest(name = "{arguments}")
    void listsOfAnything(@ValuesFrom("arrayLists") List<?>[] value) {
    }

    @GeneratedParametersTest(name = "{arguments}")
    void listsOfNumbersFromListsOfInts(@ValuesFrom("lists") List<Number>[] value) {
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

        @GeneratedParametersTest
        public void listsOfTheClass(@ValuesFrom("arrayLists") List<E>[] value) {
        }

        static List<Integer[]> ints() {
            return JavaArrayValuesFixture.ints();
        }

        static List<ArrayList<Integer>[]> arrayLists() {
            return JavaArrayValuesFixture.arrayLists();
        }
    }

    public static class OfNumbers extends Contract<Number> {
    }

    public static class OfStrings extends Contract<String> {
    }
}
