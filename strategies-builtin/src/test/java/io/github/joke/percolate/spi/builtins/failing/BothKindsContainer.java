package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;

/** Test-only: a sequence that is also a presence type. No service file of the tests names it. */
public final class BothKindsContainer implements Sequence, Presence {

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return false;
    }

    @Override
    public Optional<TypeElement> erasure(final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    public String intermediate() {
        return "java.util.stream.Stream";
    }

    @Override
    public Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    public CodeBlock wrap(final CodeBlock value, final TypeUse target, final ResolveCtx ctx) {
        return value;
    }

    @Override
    public Nullability contentNullness() {
        return Nullability.NON_NULL;
    }

    @Override
    public CodeBlock wrap(final CodeBlock value) {
        return value;
    }

    @Override
    public CodeBlock ofNullable(final CodeBlock value) {
        return value;
    }
}
