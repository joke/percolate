package io.github.joke.percolate.reactor;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.TypeUse.nonNull;

// Shared reactor FQNs and a small concrete-type builder for the reactor bridge strategies.
@UtilityClass
class Reactors {

    static final String FLUX = "reactor.core.publisher.Flux";
    static final String MONO = "reactor.core.publisher.Mono";

    // fqn<arg> as a concrete declared type, or empty when fqn is not on the compile classpath.
    @VisibleForTesting
    static Optional<TypeUse> declared(final ResolveCtx ctx, final String fqn, final TypeUse arg) {
        final var element = ctx.typeElementNamed(fqn);
        return element == null ? Optional.empty() : Optional.of(nonNull(ctx.declaredType(element, arg.getType()), arg));
    }
}
