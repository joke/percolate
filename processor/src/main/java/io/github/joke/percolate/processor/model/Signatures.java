package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.ResolvedMethod;
import lombok.experimental.UtilityClass;

import static java.util.stream.Collectors.joining;

// A method as an error names it: its name with its parameter types.
@UtilityClass
public class Signatures {

    public static String of(final ResolvedMethod method) {
        return method.getMethod().getSimpleName()
                + method.getParameterTypes().stream().map(Object::toString).collect(joining(",", "(", ")"));
    }
}
