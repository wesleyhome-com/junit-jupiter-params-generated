package com.wesleyhome.test.jupiter.generator;

import com.wesleyhome.test.jupiter.provider.AbstractParameterDataProvider;
import com.wesleyhome.test.jupiter.provider.TestParameter;

import java.util.List;

@SuppressWarnings("rawtypes")
public class JavaRawProvider extends AbstractParameterDataProvider {

    @Override
    public List<Integer> createParameterOptionsData(TestParameter testParameter) {
        return List.of(1);
    }
}
