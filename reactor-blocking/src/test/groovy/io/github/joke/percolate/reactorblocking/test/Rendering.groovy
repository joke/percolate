package io.github.joke.percolate.reactorblocking.test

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

    /** A body with the variable {@code item}, which is its variable if the content only reads it, with the same type. */
    static Body body(final String content, final boolean sameType = false) {
        [lambda    : { -> CodeBlock.of('item -> $L', CodeBlock.of(content)) },
         isIdentity: { -> sameType && content == 'item' }] as Body
    }

    static String text(final Codegen codegen, final CodeContext context) {
        CodeBlock.of('$L\n', codegen.render(context)).toString().trim()
    }

    private static CodeContext context(final CodeBlock value, final Body body) {
        [value: { -> value }, body: { -> body }, with: { CodeBlock other -> context(other, body) }] as CodeContext
    }
}
