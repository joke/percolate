package io.github.joke.percolate.reactorblocking.test

import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.TypeUse

/** Builds the goals that the engine gives to a strategy, for unit specs that ask one strategy on its own. */
final class Goals {

    private Goals() {
    }

    /** A goal for {@code target}, from {@code source} if it is given. */
    static Goal demanding(final TypeUse target, final TypeUse source = null, final boolean isElement = false) {
        new Goal() {
            TypeUse target() { target }

            Optional<TypeUse> source() { Optional.ofNullable(source) }

            Set<String> members() { [] as Set }

            List<DirectiveInput> options() { [] }

            boolean isElement() { isElement }
        }
    }
}
