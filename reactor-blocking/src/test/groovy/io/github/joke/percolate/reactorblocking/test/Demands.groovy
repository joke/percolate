package io.github.joke.percolate.reactorblocking.test

import io.github.joke.percolate.spi.Directive
import io.github.joke.percolate.spi.ProduceDemand
import io.github.joke.percolate.spi.TypeUse

/**
 * Builds the myopic {@link ProduceDemand} context the driver would hand a blocking bridge strategy, for unit specs
 * that exercise a single strategy in isolation — mirroring {@code strategies-builtin}'s
 * {@code io.github.joke.percolate.spi.builtins.test.Demands}. Every blocking strategy in this module reads only the
 * demanded type use, so {@link #demanding} is the sole factory needed here.
 */
final class Demands {

    private Demands() {
    }

    /** A bare demand asking for {@code target}, no directive, no declared children, no named slot. */
    static ProduceDemand demanding(final TypeUse demanded) {
        new ProduceDemand() {
            TypeUse target() { demanded }

            Optional<Directive> directive() { Optional.empty() }

            Optional<TypeUse> source() { Optional.empty() }

            Set<String> declaredChildren() { [] as Set }

            Optional<String> declaredTarget() { Optional.empty() }

            boolean isElement() { false }
        }
    }
}
