package io.github.joke.percolate.spi.builtins.text;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import java.math.BigDecimal;
import org.jetbrains.annotations.VisibleForTesting;

@AutoService(Extension.class)
public final class BigDecimalText extends ParsedText {

    public BigDecimalText() {
        super(BigDecimal.class);
    }

    @Override
    @VisibleForTesting
    protected Object parse(final String text) {
        return new BigDecimal(text);
    }

    @Override
    @VisibleForTesting
    protected CodeBlock parsing(final CodeBlock text) {
        return CodeBlock.of("new $T($L)", BigDecimal.class, text);
    }
}
