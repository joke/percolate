package io.github.joke.percolate.spi.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import java.net.URI;
import org.jetbrains.annotations.VisibleForTesting;

@AutoService(Extension.class)
public final class UriText extends ParsedText {

    public UriText() {
        super(URI.class);
    }

    @Override
    @VisibleForTesting
    protected Object parse(final String text) {
        return URI.create(text);
    }

    @Override
    @VisibleForTesting
    protected CodeBlock parsing(final CodeBlock text) {
        return CodeBlock.of("$T.create($L)", URI.class, text);
    }
}
