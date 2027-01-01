package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;

// A second form for Locale. It is not registered: TwoTextFormsSpec adds it to a processor path of its own.
public final class SecondLocaleText implements TextForm {

    @Override
    public boolean matches(final TypeUse type, final ResolveCtx ctx) {
        return ctx.isType(type, "java.util.Locale");
    }

    @Override
    public Optional<CodeBlock> literal(final String text, final TypeUse type, final ResolveCtx ctx) {
        return Optional.empty();
    }
}
