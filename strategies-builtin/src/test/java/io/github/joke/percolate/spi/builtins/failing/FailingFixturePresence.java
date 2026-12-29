package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;

/** Test-only presence type with a defect for {@code examples.failing.Maybe}. It matches no other type. */
public final class FailingFixturePresence implements Presence {

    private static final String MAYBE = "examples.failing.Maybe";

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isType(type, MAYBE);
    }

    @Override
    public Optional<TypeElement> erasure(final ResolveCtx ctx) {
        return Optional.ofNullable(ctx.typeElementNamed(MAYBE));
    }

    @Override
    public Nullability contentNullness() {
        return Nullability.NON_NULL;
    }

    @Override
    public CodeBlock wrap(final CodeBlock value) {
        throw new IllegalStateException("broken presence");
    }

    @Override
    public CodeBlock ofNullable(final CodeBlock value) {
        throw new IllegalStateException("broken presence");
    }
}
