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
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import reactor.core.publisher.Mono;

import static io.github.joke.percolate.reactor.Reactors.FLUX;
import static io.github.joke.percolate.reactor.Reactors.MONO;
import static io.github.joke.percolate.reactor.Reactors.declared;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Weights.CONTAINER;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;
import static io.github.joke.percolate.spi.Widening.hidesElements;
import static io.github.joke.percolate.spi.Widening.weight;
import static java.util.stream.Stream.concat;

// Downward interop bridge from one value that can be absent into the reactive world via Mono.justOrEmpty (design D5).
// It never blocks. The reactive twin of StreamOf:
//
//   Optional<T>  → Mono<T>   Mono.justOrEmpty(optional)
//   @Nullable T  → Mono<T>   Mono.justOrEmpty(value)
//   @Nullable T  → Flux<T>   Mono.justOrEmpty(value).flux(), which permits more than one subscription
//
// Each form is an offer only for a source that can be absent. For a source that is always present, a conversion with a
// nullable result would become an empty Mono, and in a Flux the element would disappear without an error. For the same
// reason, an Optional becomes a Mono only if the author declared that Mono: as an intermediate value of a Flux, it
// would
// leave out each empty element. The form for a nullable value weighs slightly more, so Mono.just wins if a conversion
// accepts null.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class JustOrEmpty implements ExpansionStrategy {

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        final var type = demand.target().getType();
        if (ctx.isType(type, MONO)) {
            return concat(fromOptional(demand, ctx), fromNullable(demand, "$T.justOrEmpty($L)", ctx))
                    .map(Offer::of);
        }
        if (ctx.isType(type, FLUX)) {
            return fromNullable(demand, "$T.justOrEmpty($L)$Z.flux()", ctx).map(Offer::of);
        }
        return Stream.empty();
    }

    @VisibleForTesting
    Stream<OperationSpec> fromOptional(final ProduceDemand demand, final ResolveCtx ctx) {
        if (demand.declaredTarget().isEmpty() || !canBeAbsent(demand, ctx)) {
            return Stream.empty();
        }
        final var to = demand.target().withNullness(NON_NULL);
        return declared(ctx, "java.util.Optional", to.argument(0))
                .map(optional -> OperationSpec.of(
                        "justOrEmpty",
                        render("$T.justOrEmpty($L)"),
                        CONTAINER,
                        List.of(new Port("optional", optional)),
                        to))
                .stream();
    }

    // Java selects justOrEmpty(Optional) for each argument that is an Optional, so this form is not possible for one.
    @VisibleForTesting
    Stream<OperationSpec> fromNullable(final ProduceDemand demand, final String format, final ResolveCtx ctx) {
        if (!isNullable(demand)) {
            return Stream.empty();
        }
        final var to = demand.target().withNullness(NON_NULL);
        final var element = to.argument(0);
        if (ctx.isOptional(element.getType()) || hidesElements(demand, element, ctx)) {
            return Stream.empty();
        }
        return Stream.of(OperationSpec.of(
                "justOrEmpty",
                render(format),
                CONTAINER + TIE_BREAK + weight(demand, element, ctx),
                List.of(new Port("value", element.withNullness(NULLABLE))),
                to));
    }

    @VisibleForTesting
    OperationCodegen render(final String format) {
        return inputs -> CodeBlock.of(format, Mono.class, inputs.single());
    }

    @VisibleForTesting
    boolean canBeAbsent(final ProduceDemand demand, final ResolveCtx ctx) {
        return demand.source().filter(source -> source.canBeAbsent(ctx)).isPresent();
    }

    // An element that is null is no empty Mono, because flatMap would leave it out without an error.
    @VisibleForTesting
    boolean isNullable(final ProduceDemand demand) {
        return !demand.isElement()
                && demand.source().filter(TypeUse::isNullable).isPresent();
    }
}
