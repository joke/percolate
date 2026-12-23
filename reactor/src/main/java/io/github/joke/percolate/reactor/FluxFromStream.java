package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Weights;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import reactor.core.publisher.Flux;

import static io.github.joke.percolate.reactor.Reactors.FLUX;
import static io.github.joke.percolate.reactor.Reactors.declared;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Offer.refusal;
import static io.github.joke.percolate.spi.Subjects.none;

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
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var to = demand.targetType();
        if (!ctx.isType(to, FLUX)) {
            return Stream.empty();
        }
        final var element = ctx.typeArgument(to, 0);
        if (demand.elementNullness(element) == NULLABLE) {
            return nullableElements(demand).stream();
        }
        return declared(ctx, "java.util.stream.Stream", element)
                .map(stream -> OperationSpec.of(
                        "fromStream",
                        (OperationCodegen) inputs -> CodeBlock.of("$T.fromStream($L)", Flux.class, inputs.single()),
                        Weights.CONTAINER,
                        List.of(new Port("stream", stream, NON_NULL)),
                        to,
                        NON_NULL))
                .map(Offer::of)
                .stream();
    }

    @VisibleForTesting
    Optional<Offer> nullableElements(final ProduceDemand demand) {
        return demand.declaredTarget()
                .map(target -> refusal(
                        none(),
                        "the elements of " + target
                                + " can be null, but a Flux cannot contain null. Remove @Nullable from"
                                + " the element type, and use a conversion whose result is not @Nullable"));
    }
}
