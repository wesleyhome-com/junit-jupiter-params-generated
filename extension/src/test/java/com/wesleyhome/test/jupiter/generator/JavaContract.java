package com.wesleyhome.test.jupiter.generator;

import com.wesleyhome.test.jupiter.defaultimpls.DefaultImplsContract;

public interface JavaContract<T> extends InterfaceBridgeTest.DefaultContract<T>, DefaultImplsContract<T> {
}
