package io.github.joke.percolate.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Body;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.ContainerView;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.conversion.Answer;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Place;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Premise.each;
import static io.github.joke.percolate.spi.conversion.Premise.source;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;

// Maps each element of a source sequence into the target sequence: the source is opened, each element is converted, and
// the result is closed into the target. The target can read the source itself instead. Both sequences are data for this
// strategy.
//
// A target that cannot contain null is refused if its elements can be null.
//
@AutoService(Extension.class)
@NoArgsConstructor
public final class SequenceMapping implements RuleStrategy {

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
        return ctx.isReferenceType(from.element()) && ctx.isReferenceType(to.element());
    }

    @VisibleForTesting
    Optional<Answer> answer(final ContainerView from, final ContainerView to, final ResolveCtx ctx) {
        final var target = (Sequence) to.getContainer();
        final var opening = opening(from, target, ctx);
        final var close = target.close(opening.getIntermediate(), to.getType(), ctx);
        if (close.isEmpty()) {
            return Optional.empty();
        }
        if (!target.acceptsNullElements() && to.element().isNullable()) {
            return Optional.of(Refusal.at(this::nullElements));
        }
        return Optional.of(Rule.of(
                EACH,
                "each",
                STEP,
                close.orElseThrow().after(mapped(opening.getOpen())),
                source(from.getType()),
                each(from.element(), to.element())));
    }

    @VisibleForTesting
    Opening opening(final ContainerView from, final Sequence target, final ResolveCtx ctx) {
        return target.read(from.getType(), ctx)
                .map(read -> new Opening(target.intermediate(), read))
                .orElseGet(() -> ownOpening((Sequence) from.getContainer()));
    }

    @VisibleForTesting
    Opening ownOpening(final Sequence source) {
        return new Opening(source.intermediate(), source.open());
    }

    // The opened source, with each element mapped if the mapping changes it. The source is asked before the body, so
    // the names of the source are taken first.
    @VisibleForTesting
    Codegen mapped(final Codegen open) {
        return code -> mappedElements(open.render(code), code.body());
    }

    @VisibleForTesting
    CodeBlock mappedElements(final CodeBlock opened, final Body body) {
        return body.isIdentity() ? opened : CodeBlock.of("$L$Z.map($L)", opened, body.lambda());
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
        Codegen open;
    }
}
