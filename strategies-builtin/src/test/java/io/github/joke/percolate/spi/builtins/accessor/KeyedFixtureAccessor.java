package io.github.joke.percolate.spi.builtins.accessor;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Accessor;
import io.github.joke.percolate.spi.Read;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.Weights.STEP_METHOD;

/**
 * Test-only accessor of a third party: it reads the segment {@code x} of a type {@code Keyed} with {@code get("x")},
 * which gives a {@code Keyed} again. It has no code for an absent object. It is inert for each other type.
 */
public final class KeyedFixtureAccessor implements Accessor {

    @Override
    public Stream<Read> accessors(final TypeUse parent, final String segment, final ResolveCtx ctx) {
        return Stream.of(segment)
                .filter(name ->
                        "x".equals(name) && ctx.qualifiedName(parent.getType()).endsWith("Keyed"))
                .map(name -> new Read(
                        "get(x)",
                        STEP_METHOD,
                        inputs -> CodeBlock.of("$L$Z.get($S)", inputs.single(), name),
                        TypeUse.nullable(parent.getType())));
    }
}
