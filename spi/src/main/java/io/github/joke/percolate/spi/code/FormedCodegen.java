package io.github.joke.percolate.spi.code;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import lombok.RequiredArgsConstructor;

/** A {@link Codegen} with a stated form. */
@RequiredArgsConstructor
final class FormedCodegen implements Codegen {

    private final Form stated;
    private final Codegen code;

    @Override
    public CodeBlock render(final CodeContext context) {
        return code.render(context);
    }

    @Override
    public Form form() {
        return stated;
    }
}
