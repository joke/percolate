package io.github.joke.percolate.builtins.text;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.IllformedLocaleException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;
import org.jetbrains.annotations.VisibleForTesting;

// Base for a class of the JDK that parses its own text. A literal is the code that the conversion from a text
// generates, and it is checked with the method that this code calls, so both accept the same texts.
@RequiredArgsConstructor
abstract class ParsedText implements TextForm {

    private final Class<?> type;

    // What the JDK reads from text, or an exception if text is no value.
    @OverrideOnly
    protected abstract Object parse(String text);

    // The code that parses text at runtime.
    @OverrideOnly
    protected abstract CodeBlock parsing(CodeBlock text);

    @Override
    public final boolean matches(final TypeUse asked, final ResolveCtx ctx) {
        return ctx.isType(asked, type.getCanonicalName());
    }

    @Override
    public final Optional<CodeBlock> literal(final String text, final TypeUse asked, final ResolveCtx ctx) {
        return parsed(text).map(value -> parsing(CodeBlock.of("$S", text)));
    }

    @Override
    public Optional<Codegen> toText(final TypeUse asked, final ResolveCtx ctx) {
        return Optional.of(code -> CodeBlock.of("$L$Z.toString()", code.value()));
    }

    @Override
    public final Optional<Codegen> fromText(final TypeUse asked, final ResolveCtx ctx) {
        return Optional.of(code -> parsing(code.value()));
    }

    // The value that the JDK reads from text, or empty.
    @VisibleForTesting
    Optional<Object> parsed(final String text) {
        try {
            return Optional.of(parse(text));
        } catch (final IllegalArgumentException | IllformedLocaleException ignored) {
            return Optional.empty();
        }
    }
}
