package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;

// tag::form[]
public final class MoneyText implements TextForm {

    @Override
    public boolean matches(final TypeUse type, final ResolveCtx ctx) {
        return "examples.extending.Money".equals(ctx.qualifiedName(type));
    }

    // The compiler checks the text of a constant with the same rule that Money.parse applies.
    @Override
    public Optional<CodeBlock> literal(final String text, final TypeUse type, final ResolveCtx ctx) {
        return text.matches("\\d+ [A-Z]{3}") ? Optional.of(parsed(type, CodeBlock.of("$S", text))) : Optional.empty();
    }

    @Override
    public Optional<Codegen> toText(final TypeUse type, final ResolveCtx ctx) {
        return Optional.of(code -> CodeBlock.of("$L.format()", code.value()));
    }

    @Override
    public Optional<Codegen> fromText(final TypeUse type, final ResolveCtx ctx) {
        return Optional.of(code -> parsed(type, code.value()));
    }

    CodeBlock parsed(final TypeUse type, final CodeBlock text) {
        return CodeBlock.of("$T.parse($L)", type.getType(), text);
    }
}
// end::form[]
