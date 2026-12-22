package com.wesleyhome.test.jupiter.java.values;

import java.util.List;

public final class JavaSingleton {

    public static final JavaSingleton INSTANCE = new JavaSingleton();

    private JavaSingleton() {
    }

    public List<Integer> ints() {
        return List.of(9);
    }
}
