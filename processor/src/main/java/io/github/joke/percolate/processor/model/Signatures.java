package io.github.joke.percolate.processor.model;

import io.github.joke.percolate.spi.method.ResolvedMethod;
import lombok.experimental.UtilityClass;

import static java.util.stream.Collectors.joining;
import static javax.lang.model.element.Modifier.PRIVATE;
import static javax.lang.model.element.Modifier.STATIC;

// A method as an error names it: its name with its parameter types.
@UtilityClass
public class Signatures {

    // Why the generated class cannot call a method that it cannot call.
    public static String whyUnusable(final ResolvedMethod method) {
        final var modifiers = method.getMethod().getModifiers();
        if (modifiers.contains(PRIVATE)) {
            return "is private";
        }
        return modifiers.contains(STATIC) ? "is static" : "is not visible to the generated class";
    }

    public static String of(final ResolvedMethod method) {
        return method.getMethod().getSimpleName()
                + method.getParameterTypes().stream().map(Object::toString).collect(joining(",", "(", ")"));
    }
}
