package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Place;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import reactor.core.publisher.Flux;

import static io.github.joke.percolate.reactor.Reactors.FLUX;
import static io.github.joke.percolate.reactor.Reactors.declared;
import static io.github.joke.percolate.spi.Weights.CONTAINER;

// Downward interop bridge Stream<T> → Flux<T> via Flux.fromStream (design D5): a target-driven conversion keyed
// on the concrete demanded Flux<T>, sourcing a concrete Stream<T> port. The JDK collection containers feed that
// Stream<T> through the shared java.util.stream.Stream intermediate (e.g. a List<DTO> → Stream<DAO>), so any
// JDK collection bridges into the reactive world without blocking.
//
// A Stream can contain null and a Flux cannot, so a Flux with @Nullable elements has no bridge: its generated code
// would
// throw a NullPointerException.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class FluxFromStream implements ExpansionStrategy {

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var to = goal.target();
        if (!ctx.isType(to.getType(), FLUX)) {
            return Stream.empty();
        }
        final var element = to.argument(0);
        if (element.isNullable()) {
            return Stream.of(Refusal.at(this::nullableElements));
        }
        return declared(ctx, "java.util.stream.Stream", element).stream()
                .map(stream -> Rule.of(
                        "fromStream",
                        CONTAINER,
                        inputs -> CodeBlock.of("$T.fromStream($L)", Flux.class, inputs.single()),
                        Premise.from(stream)));
    }

    @VisibleForTesting
    Optional<String> nullableElements(final Place place) {
        return place.isDeclared()
                ? Optional.of("the elements of " + place.description()
                        + " can be null, but a Flux cannot contain null. Remove @Nullable from"
                        + " the element type, and use a conversion whose result is not @Nullable")
                : Optional.empty();
    }
}
