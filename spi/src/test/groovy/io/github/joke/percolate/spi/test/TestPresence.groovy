package io.github.joke.percolate.spi.test

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.ResolveCtx

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** A presence container that states only what it must, so that each default of {@link Presence} stays in effect. */
class TestPresence implements Presence {

    @Override
    boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        false
    }

    @Override
    Optional<TypeElement> erasure(final ResolveCtx ctx) {
        Optional.empty()
    }

    @Override
    Nullability contentNullness() {
        Nullability.NON_NULL
    }

    @Override
    CodeBlock wrap(final CodeBlock value) {
        CodeBlock.of('Box.of($L)', value)
    }

    @Override
    CodeBlock ofNullable(final CodeBlock value) {
        CodeBlock.of('Box.ofNullable($L)', value)
    }
}
