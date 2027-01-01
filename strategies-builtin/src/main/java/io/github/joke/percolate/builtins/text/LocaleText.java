package io.github.joke.percolate.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Locale;
import java.util.Optional;
import org.jetbrains.annotations.VisibleForTesting;

// A Locale is written as its language tag. Locale.forLanguageTag gives an empty locale for "de_DE" without an error, so
// the builder reads the tag.
@AutoService(Extension.class)
public final class LocaleText extends ParsedText {

    public LocaleText() {
        super(Locale.class);
    }

    @Override
    public Optional<Codegen> toText(final TypeUse type, final ResolveCtx ctx) {
        return Optional.of(code -> CodeBlock.of("$L$Z.toLanguageTag()", code.value()));
    }

    @Override
    @VisibleForTesting
    protected Object parse(final String text) {
        return new Locale.Builder().setLanguageTag(text);
    }

    @Override
    @VisibleForTesting
    protected CodeBlock parsing(final CodeBlock text) {
        return CodeBlock.of("new $T().setLanguageTag($L).build()", Locale.Builder.class, text);
    }
}
