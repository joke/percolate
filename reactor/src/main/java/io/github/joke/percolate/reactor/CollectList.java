package io.github.joke.percolate.reactor;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.ContainerView;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.conversion.Answer;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Place;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.reactor.FluxContainer.FLUX;
import static io.github.joke.percolate.reactor.FluxContainer.STREAM;
import static io.github.joke.percolate.reactor.MonoContainer.MONO;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.code.Codegen.Form.INFERRED;
import static io.github.joke.percolate.spi.conversion.Premise.each;
import static io.github.joke.percolate.spi.conversion.Premise.source;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.EACH;

// Collects the elements of a Flux into a Mono of a sequence, without blocking: each element is converted on the Flux,
// and collectList gathers them. A List that can be changed is the result of collectList itself, each other sequence is
// made from it.
@AutoService(Extension.class)
@NoArgsConstructor
public final class CollectList implements RuleStrategy {

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        if (!ctx.isType(target, MONO)) {
            return Stream.empty();
        }
        return goal.source().flatMap(ctx::viewOf).filter(view -> ctx.isType(view.getType(), FLUX)).stream()
                .flatMap(flux -> ctx.containerOf(target.argument(0)).filter(ContainerView::isSequence).stream()
                        .flatMap(sequence -> answer(flux, sequence, ctx).stream()));
    }

    @VisibleForTesting
    Optional<Answer> answer(final ContainerView flux, final ContainerView sequence, final ResolveCtx ctx) {
        final var target = (Sequence) sequence.getContainer();
        final var close = target.close(STREAM, sequence.getType(), ctx);
        if (close.isEmpty()) {
            return Optional.empty();
        }
        if (sequence.element().isNullable()) {
            return Optional.of(Refusal.at(this::nullElements));
        }
        final var type = sequence.getType();
        final var isList = ctx.isType(type, "java.util.List") && !type.isUnmodifiable();
        return Optional.of(Rule.of(
                EACH,
                "collectList",
                STEP,
                collected(close.orElseThrow(), type, isList),
                source(flux.getType()),
                each(flux.element(), sequence.element())));
    }

    // The elements of the source, mapped if the mapping changes them, collected into a list, which close turns into the
    // target unless it is one. The source is asked before the body, so the names of the source are taken first.
    @VisibleForTesting
    Codegen collected(final Codegen close, final TypeUse type, final boolean isList) {
        return code -> collect(code, close, type, isList);
    }

    @VisibleForTesting
    CodeBlock collect(final CodeContext code, final Codegen close, final TypeUse type, final boolean isList) {
        final var operand = code.value();
        final var body = code.body();
        final var elements = body.isIdentity() ? operand : CodeBlock.of("$L$Z.map($L)", operand, body.lambda());
        final var list = CodeBlock.of("$L$Z.collectList()", elements);
        if (isList) {
            return list;
        }
        final var name = code.newName("collected");
        final var closed = close.render(code.with(CodeBlock.of("$N.stream()", name)));
        return CodeBlock.of("$L$Z.map($N -> $L)", list, name, typed(close, type, closed));
    }

    // The lambda gives the expression no type, so a code that needs one gets a cast.
    @VisibleForTesting
    CodeBlock typed(final Codegen code, final TypeUse type, final CodeBlock expression) {
        return code.form() == INFERRED ? CodeBlock.of("($T) $L", type.getType(), expression) : expression;
    }

    @VisibleForTesting
    Optional<String> nullElements(final Place place) {
        return place.isDeclared()
                ? Optional.of("the elements of " + place.description()
                        + " can be null, but a Flux cannot contain null. Remove @Nullable from"
                        + " the element type, and use a conversion whose result is not @Nullable")
                : Optional.empty();
    }
}
