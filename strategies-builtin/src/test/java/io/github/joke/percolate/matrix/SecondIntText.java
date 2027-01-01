package io.github.joke.percolate.matrix;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import javax.lang.model.type.TypeKind;

// A second form for int and Integer. It is not registered: TwoTextFormsSpec adds it to a processor path of its own.
public final class SecondIntText implements TextForm {

    @Override
    public boolean matches(final TypeUse type, final ResolveCtx ctx) {
        return ctx.kind(type) == TypeKind.INT || ctx.isType(type, "java.lang.Integer");
    }

    @Override
    public Optional<CodeBlock> literal(final String text, final TypeUse type, final ResolveCtx ctx) {
        return Optional.empty();
    }
}
