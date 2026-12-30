package io.github.joke.percolate.spi.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TextForm;
import java.util.Optional;
import javax.lang.model.type.TypeMirror;

/**
 * Test-only text form with a defect: {@link #matches} throws for {@code examples.failing.Unmatchable}, and
 * {@link #fromText} throws for {@code examples.failing.Label}. It matches no other type.
 */
public final class FailingFixtureTextForm implements TextForm {

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        if (ctx.isType(type, "examples.failing.Unmatchable")) {
            throw new IllegalStateException("broken match");
        }
        return ctx.isType(type, "examples.failing.Label");
    }

    @Override
    public Optional<CodeBlock> literal(final String text, final TypeMirror type, final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    public Optional<Codegen> fromText(final TypeMirror type, final ResolveCtx ctx) {
        throw new IllegalStateException("broken form");
    }
}
