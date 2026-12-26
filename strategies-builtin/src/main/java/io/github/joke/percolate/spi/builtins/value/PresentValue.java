package io.github.joke.percolate.spi.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.ScopeCodegen;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.builtins.container.OptionalContainer;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.present;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.ScopeCodegen.isPassedOn;
import static io.github.joke.percolate.spi.Weights.STEP;

// Maps a value that can be absent into a target that accepts absence: the present value is converted, and an absent
// value stays absent. A value is absent if it is null or an empty Presence container. The target accepts
// this if it is @Nullable or a presence type. All presence types are data for this strategy.
//
// The source of the content is never absent in the same way again, so the content starts no second mapping.
//
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class PresentValue implements ExpansionStrategy {

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        return goal.source().flatMap(source -> mapping(source, goal.target(), ctx)).stream();
    }

    @VisibleForTesting
    Optional<Rule> mapping(final TypeUse source, final TypeUse target, final ResolveCtx ctx) {
        final var from = ctx.containerOf(source.withNullness(NON_NULL)).filter(ContainerView::isPresence);
        final var to = ctx.containerOf(target.withNullness(NON_NULL)).filter(ContainerView::isPresence);
        if (source.isNullable()) {
            return ofNullable(source, target, to, ctx);
        }
        return from.flatMap(presence -> ofPresence(source, presence, target, to, ctx));
    }

    // A nullable value, which can also be a container.
    @VisibleForTesting
    Optional<Rule> ofNullable(
            final TypeUse source, final TypeUse target, final Optional<ContainerView> to, final ResolveCtx ctx) {
        final var value = source.withNullness(NON_NULL);
        if (target.isNullable()) {
            return Optional.of(rule(source, value, target, nullableToNullable(value, target, ctx)));
        }
        return to.map(presence -> intoNullable(source, value, target, presence, ctx));
    }

    // A nullable value into a presence type. A value that is a presence type itself is flattened, unless the elements
    // of
    // the target are presence types too.
    @VisibleForTesting
    Rule intoNullable(
            final TypeUse source,
            final TypeUse value,
            final TypeUse target,
            final ContainerView to,
            final ResolveCtx ctx) {
        final var type = (Presence) to.getContainer();
        final var isContainer =
                ctx.containerOf(value).filter(ContainerView::isPresence).isPresent();
        final var isFlat = isContainer
                && ctx.containerOf(to.element())
                        .filter(ContainerView::isPresence)
                        .isEmpty();
        final var content = isFlat ? target : to.element();
        final var same = !isFlat && ctx.isSameType(value.getType(), content.getType());
        return rule(source, value, content, (operand, variable, body) -> {
            final var wrapped = isContainer ? wrapContainer(type, operand) : type.ofNullable(operand);
            if (same && isPassedOn(body, variable)) {
                return wrapped;
            }
            return isFlat ? type.flatMap(wrapped, variable, body) : type.map(wrapped, variable, body);
        });
    }

    // A nullable value that is a container. Mono.justOrEmpty would take an Optional as its content, so the value gets
    // an
    // Optional of its own first.
    @VisibleForTesting
    CodeBlock wrapContainer(final Presence type, final CodeBlock value) {
        if (type instanceof OptionalContainer) {
            return type.ofNullable(value);
        }
        return type.adopt(new OptionalContainer(), CodeBlock.of("$T.ofNullable($L)", Optional.class, value));
    }

    // Null stays null. A value that only is passed on needs no code.
    @VisibleForTesting
    ScopeCodegen nullableToNullable(final TypeUse value, final TypeUse target, final ResolveCtx ctx) {
        final var same = ctx.isSameType(value.getType(), target.getType());
        return (operand, variable, body) -> same && isPassedOn(body, variable)
                ? operand
                : CodeBlock.of(
                        "$T.ofNullable($L)$Z.map($N -> $L)$Z.orElse(null)", Optional.class, operand, variable, body);
    }

    // A presence container, such as an Optional.
    @VisibleForTesting
    Optional<Rule> ofPresence(
            final TypeUse source,
            final ContainerView from,
            final TypeUse target,
            final Optional<ContainerView> to,
            final ResolveCtx ctx) {
        final var type = (Presence) from.getContainer();
        final var value = from.element().withNullness(NON_NULL);
        if (to.isPresent()) {
            return intoPresence(source, type, value, to.orElseThrow(), ctx);
        }
        if (!target.isNullable() || type.valueOrNull(CodeBlock.of("")).isEmpty()) {
            return Optional.empty();
        }
        final var same = ctx.isSameType(value.getType(), target.getType());
        return Optional.of(rule(source, value, target, (operand, variable, body) -> type.valueOrNull(
                        same && isPassedOn(body, variable) ? operand : type.map(operand, variable, body))
                .orElseThrow()));
    }

    @VisibleForTesting
    Optional<Rule> intoPresence(
            final TypeUse source,
            final Presence from,
            final TypeUse value,
            final ContainerView to,
            final ResolveCtx ctx) {
        final var type = (Presence) to.getContainer();
        final var isSameKind = type.getClass() == from.getClass();
        if (!isSameKind && from.valueOrNull(CodeBlock.of("")).isEmpty()) {
            return Optional.empty();
        }
        final var isFlat =
                ctx.containerOf(value).filter(ContainerView::isPresence).isPresent()
                        && ctx.containerOf(to.element())
                                .filter(ContainerView::isPresence)
                                .isEmpty();
        final var content = isFlat ? to.getType() : to.element().withNullness(from.contentNullness());
        final var same = !isFlat && ctx.isSameType(value.getType(), to.element().getType());
        final UnaryOperator<CodeBlock> adopted = operand -> isSameKind ? operand : type.adopt(from, operand);
        return Optional.of(rule(source, value, content, (operand, variable, body) -> {
            if (same && isPassedOn(body, variable)) {
                return adopted.apply(operand);
            }
            return adopted.apply(isFlat ? from.flatMap(operand, variable, body) : from.map(operand, variable, body));
        }));
    }

    @VisibleForTesting
    Rule rule(final TypeUse source, final TypeUse value, final TypeUse content, final ScopeCodegen codegen) {
        return Rule.mapping(Rule.Kind.PRESENT, "present", STEP, codegen, source(source), present(value, content));
    }
}
