package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Extension;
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
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.each;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.Rule.mapping;
import static io.github.joke.percolate.spi.ScopeCodegen.passingOn;
import static io.github.joke.percolate.spi.Weights.STEP;

// Maps each element of a source sequence into the target sequence: the source is opened, each element is converted, and
// the result is closed into the target. The target can read the source itself instead. Both sequences are data for this
// strategy.
//
// A target that cannot contain null is refused if its elements can be null.
//
@AutoService(Extension.class)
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
        final var target = (Sequence) to.getContainer();
        final var opening = opening(from, target, ctx);
        if (target.close(opening.getIntermediate(), CodeBlock.of(""), to.getType(), ctx)
                .isEmpty()) {
            return Optional.empty();
        }
        if (!target.acceptsNullElements() && to.element().isNullable()) {
            return Optional.of(Refusal.at(this::nullElements));
        }
        return Optional.of(mapping(
                EACH,
                "each",
                STEP,
                codegen(opening, target, to.getType(), isSame(from.element(), to.element(), ctx), ctx),
                source(from.getType()),
                each(from.element(), to.element())));
    }

    // The target reads the source itself if it can, so that it can be read again. Else the source opens itself.
    @VisibleForTesting
    Opening opening(final ContainerView from, final Sequence target, final ResolveCtx ctx) {
        final var type = from.getType();
        if (target.read(CodeBlock.of(""), type, ctx).isPresent()) {
            return new Opening(target.intermediate(), operand -> target.read(operand, type, ctx)
                    .orElseThrow());
        }
        final var source = (Sequence) from.getContainer();
        return new Opening(source.intermediate(), source::open);
    }

    @VisibleForTesting
    boolean isSame(final TypeUse from, final TypeUse to, final ResolveCtx ctx) {
        return ctx.isSameType(from.getType(), to.getType());
    }

    // Each element that only is passed on needs no call of map.
    @VisibleForTesting
    ScopeCodegen codegen(
            final Opening opening,
            final Sequence target,
            final TypeUse targetType,
            final boolean isSame,
            final ResolveCtx ctx) {
        final var open = opening.getOpen();
        final UnaryOperator<CodeBlock> closed =
                elements -> target.close(opening.getIntermediate(), elements, targetType, ctx)
                        .orElseThrow();
        return passingOn(
                isSame,
                operand -> closed.apply(open.apply(operand)),
                (operand, variable, body) ->
                        closed.apply(CodeBlock.of("$L$Z.map($N -> $L)", open.apply(operand), variable, body)));
    }

    @VisibleForTesting
    Optional<String> nullElements(final Place place) {
        return place.isDeclared()
                ? Optional.of("the elements of " + place.description()
                        + " can be null, but this sequence cannot contain null. Remove @Nullable from"
                        + " the element type, and use a conversion whose result is not @Nullable")
                : Optional.empty();
    }

    // How the source becomes the intermediate type on which its elements are mapped.
    @Value
    static class Opening {
        String intermediate;
        UnaryOperator<CodeBlock> open;
    }
}
