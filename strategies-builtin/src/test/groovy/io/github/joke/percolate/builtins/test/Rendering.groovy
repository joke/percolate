package io.github.joke.percolate.builtins.test

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.Body
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen

/**
 * The context of a step with one value and at most one body, so that a spec can render a code that is composed of
 * others and read the whole text.
 */
class Rendering {

    static CodeContext of(final String value, final Body body = null) {
        context(CodeBlock.of(value), body)
    }

    /** A body with the variable {@code v}. It is its variable if it only reads it and keeps its type. */
    static Body body(final String content, final boolean sameType = false) {
        [lambda    : { -> CodeBlock.of('v -> $L', CodeBlock.of(content)) },
         isIdentity: { -> sameType && content == 'v' }] as Body
    }

    static String text(final Codegen codegen, final CodeContext context) {
        CodeBlock.of('$L\n', codegen.render(context)).toString().trim()
    }

    private static CodeContext context(final CodeBlock value, final Body body) {
        [value: { -> value }, body: { -> body }, with: { CodeBlock other -> context(other, body) }] as CodeContext
    }
}
