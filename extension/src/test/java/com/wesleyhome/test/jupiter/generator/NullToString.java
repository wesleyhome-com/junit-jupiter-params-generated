package com.wesleyhome.test.jupiter.generator;

/** Kotlin can't declare a {@code toString()} that returns null; Java can. */
public final class NullToString {
    @Override
    public String toString() {
        return null;
    }
}
