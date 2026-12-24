package io.github.joke.percolate.reactor.test

import io.github.joke.percolate.spi.Directive
import io.github.joke.percolate.spi.ProduceDemand
import io.github.joke.percolate.spi.TypeUse

/**
 * Builds the myopic {@link ProduceDemand} the driver would hand a producer strategy, for unit specs that exercise a
 * single {@code reactor} strategy in isolation. Mirrors {@code strategies-builtin}'s test-only {@code Demands}
 * helper (not shared across modules, so re-declared here) narrowed to what the reactor strategies actually read:
 * the demanded type use, its source and its words — none of them consult the directive or the declared-children set.
 */
final class Demands {

    private Demands() {
    }

    /** A bare demand asking for {@code target}, no directive, no declared children, with an optional source and words. */
    static ProduceDemand demanding(final TypeUse demanded, final TypeUse source = null, final String words = null,
                                    final boolean element = false) {
        new ProduceDemand() {
            TypeUse target() { demanded }

            Optional<Directive> directive() { Optional.empty() }

            Optional<TypeUse> source() { Optional.ofNullable(source) }

            Set<String> declaredChildren() { [] as Set }

            Optional<String> declaredTarget() { Optional.ofNullable(words) }

            boolean isElement() { element }
        }
    }
}
