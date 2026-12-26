package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;

/**
 * Test-only presence type of a third party whose value cannot be read: {@code m.Latch}. It is inert for each other
 * type.
 */
public final class LatchContainer implements Presence {

    private static final String LATCH = "m.Latch";
    private static final ClassName TYPE = ClassName.get("m", "Latch");

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.typeElementNamed(LATCH) != null && ctx.isType(type, LATCH);
    }

    @Override
    public Optional<TypeElement> erasure(final ResolveCtx ctx) {
        return Optional.ofNullable(ctx.typeElementNamed(LATCH));
    }

    @Override
    public Nullability contentNullness() {
        return NON_NULL;
    }

    @Override
    public CodeBlock wrap(final CodeBlock value) {
        return CodeBlock.of("$T.of($L)", TYPE, value);
    }

    @Override
    public CodeBlock ofNullable(final CodeBlock value) {
        return CodeBlock.of("$T.ofNullable($L)", TYPE, value);
    }
}
