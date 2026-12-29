package io.github.joke.percolate.spi.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Extension;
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
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Premise.present;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.Kind.PRESENT;
import static io.github.joke.percolate.spi.ScopeCodegen.passingOn;
import static io.github.joke.percolate.spi.Weights.STEP;
import static java.util.function.UnaryOperator.identity;

// Maps a value that can be absent into a target that accepts absence: the present value is converted, and an absent
// value stays absent. A value is absent if it is null or an empty Presence container. The target accepts
// this if it is @Nullable or a presence type. All presence types are data for this strategy.
//
// The source of the content is never absent in the same way again, so the content starts no second mapping.
//
@AutoService(Extension.class)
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
            // For equal types the present value is mapped as a value of equal types, so no method takes it. The content
            // is that of the target, because equal types can have different marks for modifiability.
            final var content = source.equals(target) ? target.withNullness(NON_NULL) : target;
            return Optional.of(rule(source, value, content, nullableToNullable(value, content, ctx)));
        }
        return to.map(presence -> intoNullable(source, value, target, presence, ctx));
    }

    // A nullable value into a presence type. A value that is a presence type itself is flattened, unless the elements
    // of the target are presence types too.
    @VisibleForTesting
    Rule intoNullable(
            final TypeUse source,
            final TypeUse value,
            final TypeUse target,
            final ContainerView to,
            final ResolveCtx ctx) {
        final var type = (Presence) to.getContainer();
        final var isContainer = isPresence(value, ctx);
        final var isFlat = isFlat(isContainer, to, ctx);
        final var content = isFlat ? target : to.element();
        final var same = isSameValue(isFlat, value, content, ctx);
        final UnaryOperator<CodeBlock> wrap = operand -> wrapped(type, isContainer, operand);
        return rule(
                source,
                value,
                content,
                passingOn(
                        same,
                        wrap,
                        (operand, variable, body) -> mapped(type, isFlat, wrap.apply(operand), variable, body)));
    }

    @VisibleForTesting
    boolean isPresence(final TypeUse type, final ResolveCtx ctx) {
        return ctx.containerOf(type).filter(ContainerView::isPresence).isPresent();
    }

    // A container inside of a container is flattened, unless the outer one keeps it as its value.
    @VisibleForTesting
    boolean isFlat(final boolean isContainer, final ContainerView to, final ResolveCtx ctx) {
        return isContainer && !isPresence(to.element(), ctx);
    }

    @VisibleForTesting
    boolean isSameValue(final boolean isFlat, final TypeUse value, final TypeUse content, final ResolveCtx ctx) {
        return !isFlat && ctx.isSameType(value.getType(), content.getType());
    }

    @VisibleForTesting
    CodeBlock wrapped(final Presence type, final boolean isContainer, final CodeBlock value) {
        return isContainer ? wrapContainer(type, value) : type.ofNullable(value);
    }

    // A nullable value that is a container. Mono.justOrEmpty would take an Optional as its content, so the value gets
    // an Optional of its own first.
    @VisibleForTesting
    CodeBlock wrapContainer(final Presence type, final CodeBlock value) {
        if (type instanceof OptionalContainer) {
            return type.ofNullable(value);
        }
        return type.adopt(new OptionalContainer(), CodeBlock.of("$T.ofNullable($L)", Optional.class, value));
    }

    @VisibleForTesting
    CodeBlock mapped(
            final Presence type,
            final boolean isFlat,
            final CodeBlock container,
            final String variable,
            final CodeBlock body) {
        return isFlat ? type.flatMap(container, variable, body) : type.map(container, variable, body);
    }

    // Null stays null. A value that only is passed on needs no code.
    @VisibleForTesting
    ScopeCodegen nullableToNullable(final TypeUse value, final TypeUse target, final ResolveCtx ctx) {
        return passingOn(
                ctx.isSameType(value.getType(), target.getType()),
                identity(),
                (operand, variable, body) -> CodeBlock.of(
                        "$T.ofNullable($L)$Z.map($N -> $L)$Z.orElse(null)", Optional.class, operand, variable, body));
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
        return to.isPresent()
                ? intoPresence(source, type, value, to.orElseThrow(), ctx)
                : intoValue(source, type, value, target, ctx);
    }

    // The value of a presence container, or null.
    @VisibleForTesting
    Optional<Rule> intoValue(
            final TypeUse source,
            final Presence type,
            final TypeUse value,
            final TypeUse target,
            final ResolveCtx ctx) {
        if (!target.isNullable() || type.valueOrNull(CodeBlock.of("")).isEmpty()) {
            return Optional.empty();
        }
        final UnaryOperator<CodeBlock> read =
                container -> type.valueOrNull(container).orElseThrow();
        final var codegen = passingOn(
                ctx.isSameType(value.getType(), target.getType()),
                read,
                (operand, variable, body) -> read.apply(type.map(operand, variable, body)));
        return Optional.of(rule(source, value, target, codegen));
    }

    @VisibleForTesting
    Optional<Rule> intoPresence(
            final TypeUse source,
            final Presence from,
            final TypeUse value,
            final ContainerView to,
            final ResolveCtx ctx) {
        return isAdoptable(from, (Presence) to.getContainer())
                ? Optional.of(adopting(source, from, value, to, ctx))
                : Optional.empty();
    }

    // Another presence type takes the value only if it can be read without blocking.
    @VisibleForTesting
    boolean isAdoptable(final Presence from, final Presence to) {
        return from.getClass() == to.getClass()
                || from.valueOrNull(CodeBlock.of("")).isPresent();
    }

    @VisibleForTesting
    Rule adopting(
            final TypeUse source,
            final Presence from,
            final TypeUse value,
            final ContainerView to,
            final ResolveCtx ctx) {
        final var type = (Presence) to.getContainer();
        final var isFlat = isFlat(isPresence(value, ctx), to, ctx);
        final var content = isFlat ? to.getType() : to.element().withNullness(from.acceptsNull() ? NULLABLE : NON_NULL);
        final var same = isSameValue(isFlat, value, to.element(), ctx);
        final var adopted = adopter(from, type);
        final var codegen = passingOn(
                same,
                adopted,
                (operand, variable, body) -> adoptedMapping(from, type, isFlat, operand, variable, body));
        return rule(source, value, content, codegen);
    }

    // A flattened body gives a container of the target type already, so the value is adopted before the mapping.
    @VisibleForTesting
    CodeBlock adoptedMapping(
            final Presence from,
            final Presence to,
            final boolean isFlat,
            final CodeBlock operand,
            final String variable,
            final CodeBlock body) {
        final var adopted = adopter(from, to);
        return isFlat
                ? to.flatMap(adopted.apply(operand), variable, body)
                : adopted.apply(from.map(operand, variable, body));
    }

    // A value of another presence type becomes one of the target type.
    @VisibleForTesting
    UnaryOperator<CodeBlock> adopter(final Presence from, final Presence to) {
        return from.getClass() == to.getClass() ? identity() : operand -> to.adopt(from, operand);
    }

    @VisibleForTesting
    Rule rule(final TypeUse source, final TypeUse value, final TypeUse content, final ScopeCodegen codegen) {
        return Rule.mapping(PRESENT, "present", STEP, codegen, source(source), present(value, content));
    }
}
