package io.github.joke.percolate.reactorblocking;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.ScopeCodegen;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.each;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.ScopeCodegen.isPassedOn;
import static io.github.joke.percolate.spi.Weights.STEP;

// Maps a Flux into a sequence that is no Flux, and blocks for it: the elements are converted on the stream of the Flux.
// A List whose elements are only passed on is collectList().block().
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class BlockingFlux implements ExpansionStrategy {

    private static final String FLUX = "reactor.core.publisher.Flux";
    private static final String STREAM = "java.util.stream.Stream";

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().withNullness(NON_NULL);
        return goal
                .source()
                .flatMap(ctx::viewOf)
                .filter(view -> ctx.isType(view.getType().getType(), FLUX))
                .stream()
                .flatMap(flux -> ctx.containerOf(target).filter(ContainerView::isSequence).stream()
                        .filter(sequence -> !ctx.isType(sequence.getType().getType(), FLUX))
                        .filter(sequence -> isClosable(sequence, ctx))
                        .map(sequence -> ruleFor(flux, sequence, ctx)));
    }

    @VisibleForTesting
    boolean isClosable(final ContainerView sequence, final ResolveCtx ctx) {
        return ((Sequence) sequence.getContainer())
                .close(STREAM, CodeBlock.of(""), sequence.getType(), ctx)
                .isPresent();
    }

    @VisibleForTesting
    Rule ruleFor(final ContainerView flux, final ContainerView sequence, final ResolveCtx ctx) {
        final var isSame =
                ctx.isSameType(flux.element().getType(), sequence.element().getType());
        return Rule.mapping(
                Rule.Kind.EACH,
                "block",
                STEP,
                codegen((Sequence) sequence.getContainer(), sequence.getType(), isSame, ctx),
                source(flux.getType()),
                each(flux.element(), sequence.element()));
    }

    @VisibleForTesting
    ScopeCodegen codegen(final Sequence target, final TypeUse targetType, final boolean isSame, final ResolveCtx ctx) {
        final var isList = ctx.isList(targetType.getType());
        return (operand, variable, body) -> {
            final var passedOn = isSame && isPassedOn(body, variable);
            if (passedOn && isList) {
                return CodeBlock.of("$L$Z.collectList()$Z.block()", operand);
            }
            final var opened = CodeBlock.of("$L$Z.toStream()", operand);
            final var mapped = passedOn ? opened : CodeBlock.of("$L$Z.map($N -> $L)", opened, variable, body);
            return target.close(STREAM, mapped, targetType, ctx).orElseThrow();
        };
    }
}
