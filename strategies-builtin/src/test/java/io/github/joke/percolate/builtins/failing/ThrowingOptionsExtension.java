package io.github.joke.percolate.builtins.failing;

import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;

/** Test-only: it cannot state its options. No service file of the tests names it. */
public final class ThrowingOptionsExtension implements DirectiveReader {

    @Override
    public Stream<CompilerOption> options() {
        throw new IllegalStateException("broken options");
    }

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {}
}
