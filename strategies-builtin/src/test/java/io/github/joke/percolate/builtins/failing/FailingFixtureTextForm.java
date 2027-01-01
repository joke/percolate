package io.github.joke.percolate.builtins.failing;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;

/**
 * Test-only text form with a defect: {@link #matches} throws for {@code examples.failing.Unmatchable}, and
 * {@link #fromText} throws for {@code examples.failing.Label}. It matches no other type.
 */
public final class FailingFixtureTextForm implements TextForm {

    @Override
    public boolean matches(final TypeUse type, final ResolveCtx ctx) {
        if (ctx.isType(type, "examples.failing.Unmatchable")) {
            throw new IllegalStateException("broken match");
        }
        return ctx.isType(type, "examples.failing.Label");
    }

    @Override
    public Optional<CodeBlock> literal(final String text, final TypeUse type, final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    public Optional<Codegen> fromText(final TypeUse type, final ResolveCtx ctx) {
        throw new IllegalStateException("broken form");
    }
}
