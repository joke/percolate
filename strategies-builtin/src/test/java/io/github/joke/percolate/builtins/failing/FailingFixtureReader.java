package io.github.joke.percolate.builtins.failing;

import io.github.joke.percolate.spi.directive.CallableSink;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import io.github.joke.percolate.spi.directive.LevelSink;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;

/**
 * Test-only reader with a defect: it throws for a method with the name {@code explode}, for a type with the name
 * {@code ExplodingMapper}, and for a callable method with a parameter named {@code explodingArgument}. It declares
 * nothing.
 */
public final class FailingFixtureReader implements DirectiveReader {

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        if (method.getSimpleName().contentEquals("explode")) {
            throw new IllegalStateException("broken reader");
        }
    }

    @Override
    public void readCallable(final ExecutableElement method, final CallableSink sink) {
        if (method.getParameters().stream()
                .anyMatch(parameter -> parameter.getSimpleName().contentEquals("explodingArgument"))) {
            throw new IllegalStateException("broken reader");
        }
    }

    @Override
    public void readMapper(final TypeElement mapper, final LevelSink sink) {
        if (mapper.getSimpleName().contentEquals("ExplodingMapper")) {
            throw new IllegalStateException("broken reader");
        }
    }
}
