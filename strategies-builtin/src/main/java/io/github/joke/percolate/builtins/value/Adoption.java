package io.github.joke.percolate.builtins.value;

import io.github.joke.percolate.lib.javapoet.TypeName;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Presence;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.code.Codegen.Form.INFERRED;

// How one presence type takes the value of another one. A value of the same type is taken as it is.
@NoArgsConstructor
final class Adoption {

    // Another presence type takes the value only if it can be read without blocking.
    @VisibleForTesting
    boolean isAdoptable(final Presence from, final Presence to) {
        return from.getClass() == to.getClass() || from.valueOrNull().isPresent();
    }

    // The code that gives the container of from, whose content has the type content, as one of to.
    @VisibleForTesting
    Codegen adopter(final Presence from, final Presence to, final TypeUse content) {
        return from.getClass() == to.getClass() ? CodeContext::value : to.adopt(readable(from, content));
    }

    // The code for a content that needs a mapping. A flat mapping adopts the value of the source and then maps it. Each
    // other one maps the source and adopts the result.
    @VisibleForTesting
    Codegen mapped(
            final Presence from, final Presence to, final boolean isFlat, final TypeUse value, final TypeUse content) {
        return isFlat
                ? to.flatMap().after(adopter(from, to, value))
                : adopter(from, to, content).after(from.map());
    }

    // The presence type that another one adopts. Only one with an inferred read needs the type of its content.
    @VisibleForTesting
    Presence readable(final Presence from, final TypeUse content) {
        return isInferredRead(from.valueOrNull()) || isInferredRead(from.asOptional())
                ? new CastPresence(from, TypeName.get(content.getType()))
                : from;
    }

    @VisibleForTesting
    boolean isInferredRead(final Optional<Codegen> read) {
        return read.filter(code -> code.form() == INFERRED).isPresent();
    }
}
