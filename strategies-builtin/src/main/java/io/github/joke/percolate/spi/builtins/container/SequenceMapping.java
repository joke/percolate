package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Place;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ScopeCodegen;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.each;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.Rule.mapping;
import static io.github.joke.percolate.spi.ScopeCodegen.passingOn;
import static io.github.joke.percolate.spi.Weights.STEP;

// Maps each element of a source sequence into the target sequence: the source is opened, each element is converted, and
// the result is closed into the target. Both sequences are data for this strategy.
//
// A target that cannot contain null is refused if its elements can be null.
//
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class SequenceMapping implements ExpansionStrategy {

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().withNullness(NON_NULL);
        return goal.source().flatMap(ctx::viewOf).filter(ContainerView::isSequence).stream()
                .flatMap(from -> ctx.containerOf(target).filter(ContainerView::isSequence).stream()
                        .filter(to -> hasElements(from, to, ctx))
                        .flatMap(to -> answer(from, to, ctx).stream()));
    }

    // Arrays of primitives are not mapped.
    @VisibleForTesting
    boolean hasElements(final ContainerView from, final ContainerView to, final ResolveCtx ctx) {
        return ctx.isReferenceType(from.element().getType())
                && ctx.isReferenceType(to.element().getType());
    }

    @VisibleForTesting
    Optional<Answer> answer(final ContainerView from, final ContainerView to, final ResolveCtx ctx) {
        final var source = (Sequence) from.getContainer();
        final var target = (Sequence) to.getContainer();
        final var intermediate = source.intermediate();
        if (target.close(intermediate, CodeBlock.of(""), to.getType(), ctx).isEmpty()) {
            return Optional.empty();
        }
        if (!target.acceptsNullElements() && to.element().isNullable()) {
            return Optional.of(Refusal.at(this::nullElements));
        }
        return Optional.of(mapping(
                EACH,
                "each",
                STEP,
                codegen(source, target, to.getType(), isSame(from.element(), to.element(), ctx), ctx),
                source(from.getType()),
                each(from.element(), to.element())));
    }

    @VisibleForTesting
    boolean isSame(final TypeUse from, final TypeUse to, final ResolveCtx ctx) {
        return ctx.isSameType(from.getType(), to.getType());
    }

    // Each element that only is passed on needs no call of map.
    @VisibleForTesting
    ScopeCodegen codegen(
            final Sequence source,
            final Sequence target,
            final TypeUse targetType,
            final boolean isSame,
            final ResolveCtx ctx) {
        final UnaryOperator<CodeBlock> closed = elements ->
                target.close(source.intermediate(), elements, targetType, ctx).orElseThrow();
        return passingOn(
                isSame,
                operand -> closed.apply(source.open(operand)),
                (operand, variable, body) ->
                        closed.apply(CodeBlock.of("$L$Z.map($N -> $L)", source.open(operand), variable, body)));
    }

    @VisibleForTesting
    Optional<String> nullElements(final Place place) {
        return place.isDeclared()
                ? Optional.of("the elements of " + place.description()
                        + " can be null, but this sequence cannot contain null. Remove @Nullable from"
                        + " the element type, and use a conversion whose result is not @Nullable")
                : Optional.empty();
    }
}
