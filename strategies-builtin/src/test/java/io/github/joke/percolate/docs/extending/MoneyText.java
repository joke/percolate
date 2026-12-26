package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TextForm;
import java.util.Optional;
import javax.lang.model.type.TypeMirror;

// tag::form[]
public final class MoneyText implements TextForm {

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return "examples.extending.Money".equals(ctx.qualifiedName(type));
    }

    // The compiler checks the text of a constant with the same rule that Money.parse applies.
    @Override
    public Optional<CodeBlock> literal(final String text, final TypeMirror type, final ResolveCtx ctx) {
        return text.matches("\\d+ [A-Z]{3}") ? fromText(CodeBlock.of("$S", text), type, ctx) : Optional.empty();
    }

    @Override
    public Optional<CodeBlock> toText(final CodeBlock value, final TypeMirror type, final ResolveCtx ctx) {
        return Optional.of(CodeBlock.of("$L.format()", value));
    }

    @Override
    public Optional<CodeBlock> fromText(final CodeBlock text, final TypeMirror type, final ResolveCtx ctx) {
        return Optional.of(CodeBlock.of("$T.parse($L)", type, text));
    }
}
// end::form[]
