package io.github.joke.percolate.reactorblocking;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Body;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.ContainerView;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.conversion.Premise.each;
import static io.github.joke.percolate.spi.conversion.Premise.source;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;

// Maps a Flux into a sequence that is no Flux, and blocks for it: the elements are converted on the stream of the Flux.
// A List that can be changed and whose elements are only passed on is collectList().block().
@AutoService(Extension.class)
@NoArgsConstructor
public final class BlockingFlux implements RuleStrategy {

    private static final String FLUX = "reactor.core.publisher.Flux";
    private static final String STREAM = "java.util.stream.Stream";

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().withNullness(NON_NULL);
        return goal.source().flatMap(ctx::viewOf).filter(view -> ctx.isType(view.getType(), FLUX)).stream()
                .flatMap(flux -> ctx.containerOf(target).filter(ContainerView::isSequence).stream()
                        .filter(sequence -> !ctx.isType(sequence.getType(), FLUX))
                        .flatMap(sequence ->
                                close(sequence, ctx).stream().map(close -> ruleFor(flux, sequence, close, ctx))));
    }

    @VisibleForTesting
    Optional<Codegen> close(final ContainerView sequence, final ResolveCtx ctx) {
        return ((Sequence) sequence.getContainer()).close(STREAM, sequence.getType(), ctx);
    }

    @VisibleForTesting
    Rule ruleFor(final ContainerView flux, final ContainerView sequence, final Codegen close, final ResolveCtx ctx) {
        final var type = sequence.getType();
        final var isList = ctx.isType(type, "java.util.List") && !type.isUnmodifiable();
        final var closed = close.after(mappedStream());
        return Rule.of(
                EACH,
                "block",
                STEP,
                isList ? blockedList(closed) : closed,
                source(flux.getType()),
                each(flux.element(), sequence.element()));
    }

    // The source is asked before the body, so the names of the source are taken first.
    @VisibleForTesting
    Codegen mappedStream() {
        return code -> streamed(code.value(), code.body());
    }

    @VisibleForTesting
    CodeBlock streamed(final CodeBlock operand, final Body body) {
        return body.isIdentity()
                ? CodeBlock.of("$L$Z.toStream()", operand)
                : CodeBlock.of("$L$Z.toStream()$Z.map($L)", operand, body.lambda());
    }

    // A list of the elements as they are needs no stream.
    @VisibleForTesting
    Codegen blockedList(final Codegen otherwise) {
        return code -> listed(code, otherwise);
    }

    @VisibleForTesting
    CodeBlock listed(final CodeContext code, final Codegen otherwise) {
        final var operand = code.value();
        return code.body().isIdentity()
                ? CodeBlock.of("$L$Z.collectList()$Z.block()", operand)
                : otherwise.render(code);
    }
}
