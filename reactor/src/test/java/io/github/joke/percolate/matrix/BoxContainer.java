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
 * Test-only presence type of a third party: {@code m.Box}, whose value can be read, and which cannot be given as an
 * {@code Optional}. It is inert for each other type.
 */
public final class BoxContainer implements Presence {

    private static final String BOX = "m.Box";
    private static final ClassName TYPE = ClassName.get("m", "Box");

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.typeElementNamed(BOX) != null && ctx.isType(type, BOX);
    }

    @Override
    public Optional<TypeElement> erasure(final ResolveCtx ctx) {
        return Optional.ofNullable(ctx.typeElementNamed(BOX));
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

    @Override
    public Optional<CodeBlock> valueOrNull(final CodeBlock container) {
        return Optional.of(CodeBlock.of("$L.orNull()", container));
    }
}
