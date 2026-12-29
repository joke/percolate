package io.github.joke.percolate.spi.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import java.util.UUID;
import org.jetbrains.annotations.VisibleForTesting;

@AutoService(Extension.class)
public final class UuidText extends ParsedText {

    public UuidText() {
        super(UUID.class);
    }

    @Override
    @VisibleForTesting
    protected Object parse(final String text) {
        return UUID.fromString(text);
    }

    @Override
    @VisibleForTesting
    protected CodeBlock parsing(final CodeBlock text) {
        return CodeBlock.of("$T.fromString($L)", UUID.class, text);
    }
}
