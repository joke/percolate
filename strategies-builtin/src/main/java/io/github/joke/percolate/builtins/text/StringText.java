package io.github.joke.percolate.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import lombok.NoArgsConstructor;

// A String is its own text: the literal is the text verbatim, and there is nothing to convert.
@AutoService(Extension.class)
@NoArgsConstructor
public final class StringText implements TextForm {

    @Override
    public boolean matches(final TypeUse type, final ResolveCtx ctx) {
        return ctx.isType(type, "java.lang.String");
    }

    @Override
    public Optional<CodeBlock> literal(final String text, final TypeUse type, final ResolveCtx ctx) {
        return Optional.of(CodeBlock.of("$S", text));
    }
}
