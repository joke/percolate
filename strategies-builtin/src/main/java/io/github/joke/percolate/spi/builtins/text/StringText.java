package io.github.joke.percolate.spi.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TextForm;
import java.util.Optional;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;

// A String is its own text: the literal is the text verbatim, and there is nothing to convert.
@AutoService(Extension.class)
@NoArgsConstructor
public final class StringText implements TextForm {

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isType(type, "java.lang.String");
    }

    @Override
    public Optional<CodeBlock> literal(final String text, final TypeMirror type, final ResolveCtx ctx) {
        return Optional.of(CodeBlock.of("$S", text));
    }
}
