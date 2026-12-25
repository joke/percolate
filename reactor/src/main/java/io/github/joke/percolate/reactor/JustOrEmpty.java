package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import reactor.core.publisher.Mono;

import static io.github.joke.percolate.reactor.Reactors.FLUX;
import static io.github.joke.percolate.reactor.Reactors.MONO;
import static io.github.joke.percolate.reactor.Reactors.declared;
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
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var type = goal.target().getType();
        if (ctx.isType(type, MONO)) {
            return concat(fromOptional(goal, ctx), fromNullable(goal, "$T.justOrEmpty($L)", ctx));
        }
        return ctx.isType(type, FLUX) ? fromNullable(goal, "$T.justOrEmpty($L)$Z.flux()", ctx) : Stream.empty();
    }

    @VisibleForTesting
    Stream<Rule> fromOptional(final Goal goal, final ResolveCtx ctx) {
        if (goal.source().filter(source -> source.canBeAbsent(ctx)).isEmpty()) {
            return Stream.empty();
        }
        return declared(ctx, "java.util.Optional", goal.target().argument(0)).stream()
                .map(optional ->
                        Rule.of("justOrEmpty", CONTAINER, render("$T.justOrEmpty($L)"), Premise.from(optional)));
    }

    // Java selects justOrEmpty(Optional) for each argument that is an Optional, so this form is not possible for one.
    @VisibleForTesting
    Stream<Rule> fromNullable(final Goal goal, final String format, final ResolveCtx ctx) {
        final var element = goal.target().argument(0);
        if (!isNullable(goal) || ctx.isOptional(element.getType()) || hidesElements(goal, element, ctx)) {
            return Stream.empty();
        }
        return Stream.of(Rule.of(
                "justOrEmpty",
                CONTAINER + TIE_BREAK + weight(goal, element, ctx),
                render(format),
                Premise.from(element.withNullness(NULLABLE))));
    }

    @VisibleForTesting
    OperationCodegen render(final String format) {
        return inputs -> CodeBlock.of(format, Mono.class, inputs.single());
    }

    // An element that is null is no empty Mono, because flatMap would leave it out without an error.
    @VisibleForTesting
    boolean isNullable(final Goal goal) {
        return !goal.isElement() && goal.source().filter(TypeUse::isNullable).isPresent();
    }
}
