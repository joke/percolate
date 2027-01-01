package io.github.joke.percolate.builtins.accessor;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.accessor.Accessor;
import io.github.joke.percolate.spi.accessor.Read;
import io.github.joke.percolate.spi.type.TypeUse;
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
                .filter(name -> "x".equals(name) && ctx.qualifiedName(parent).endsWith("Keyed"))
                .map(name -> Read.withoutMember(
                        "get(x)",
                        STEP_METHOD,
                        code -> CodeBlock.of("$L$Z.get($S)", code.value(), name),
                        TypeUse.nullable(parent.getType())));
    }
}
