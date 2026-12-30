package io.github.joke.percolate.spi.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Body;
import io.github.joke.percolate.spi.CodeContext;
import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.RuleStrategy;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.builtins.assembly.DirectAssign;
import io.github.joke.percolate.spi.builtins.container.OptionalContainer;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Codegen.Form.INFERRED;
import static io.github.joke.percolate.spi.Codegen.inferred;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Premise.present;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.Kind.PRESENT;
import static io.github.joke.percolate.spi.Weights.STEP;

// Maps a value that can be absent into a target that accepts absence: the present value is converted, and an absent
// value stays absent. A value is absent if it is null or an empty Presence container. The target accepts
// this if it is @Nullable or a presence type. All presence types are data for this strategy.
//
// The source of the content is never absent in the same way again, so the content starts no second mapping.
//
@AutoService(Extension.class)
@NoArgsConstructor
public final class PresentValue implements RuleStrategy {

    private final DirectAssign directAssign = new DirectAssign();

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
            return Optional.of(rule(source, value, content, nullableToNullable()));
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
        final var wrap = wrapped(type, isContainer);
        final var mapped = mapped(type, isFlat).after(wrap);
        final var isPassed = isPassed(isFlat, value, content, ctx);
        return rule(source, value, content, passingOn(isFlat, isPassed, wrap, mapped));
    }

    // Whether the body for value is expected to be its variable: the content has the Java type of the value, and takes
    // the value as it is. A container that percolate copies is not passed on, so its body is the copy.
    @VisibleForTesting
    boolean isKept(final TypeUse value, final TypeUse content, final ResolveCtx ctx) {
        return ctx.isSameType(value.getType(), content.getType())
                && directAssign.isUsable(value, content, ctx)
                && value.partsAgree(content);
    }

    // A flat mapping needs its call, also for a value that is kept.
    @VisibleForTesting
    boolean isPassed(final boolean isFlat, final TypeUse value, final TypeUse content, final ResolveCtx ctx) {
        return !isFlat && isKept(value, content, ctx);
    }

    // passed renders the step if the body only reads its variable, so no call for it is necessary. A flat mapping
    // needs the call. The rule states the form of the code that is expected to render, so the engine adds a cast only
    // where the place gives no type.
    @VisibleForTesting
    Codegen passingOn(final boolean isFlat, final boolean isPassed, final Codegen passed, final Codegen otherwise) {
        final Codegen code = context -> passOn(context, isFlat, passed, otherwise);
        final var expected = isPassed ? passed : otherwise;
        return expected.form() == INFERRED ? inferred(code) : code;
    }

    // The value is asked before the body, so the names of the value are taken first.
    @VisibleForTesting
    CodeBlock passOn(final CodeContext code, final boolean isFlat, final Codegen passed, final Codegen otherwise) {
        code.value();
        return !isFlat && code.body().isIdentity() ? passed.render(code) : otherwise.render(code);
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
    Codegen wrapped(final Presence type, final boolean isContainer) {
        return isContainer ? wrapContainer(type) : type.ofNullable();
    }

    @VisibleForTesting
    Codegen wrapContainer(final Presence type) {
        if (type instanceof OptionalContainer) {
            return type.ofNullable();
        }
        return type.adopt(new OptionalContainer())
                .after(code -> CodeBlock.of("$T.ofNullable($L)", Optional.class, code.value()));
    }

    @VisibleForTesting
    Codegen mapped(final Presence type, final boolean isFlat) {
        return isFlat ? type.flatMap() : type.map();
    }

    @VisibleForTesting
    Codegen nullableToNullable() {
        return code -> mappedOrNull(code.value(), code.body());
    }

    @VisibleForTesting
    CodeBlock mappedOrNull(final CodeBlock operand, final Body body) {
        return body.isIdentity()
                ? operand
                : CodeBlock.of("$T.ofNullable($L)$Z.map($L)$Z.orElse(null)", Optional.class, operand, body.lambda());
    }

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
        if (!target.isNullable()) {
            return Optional.empty();
        }
        return type.valueOrNull().map(read -> valueRule(source, type, value, target, read, ctx));
    }

    @VisibleForTesting
    Rule valueRule(
            final TypeUse source,
            final Presence type,
            final TypeUse value,
            final TypeUse target,
            final Codegen read,
            final ResolveCtx ctx) {
        final var passing = passingOn(false, isKept(value, target, ctx), read, read.after(type.map()));
        return rule(source, value, target, passing);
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
        return from.getClass() == to.getClass() || from.valueOrNull().isPresent();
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
        final var adopted = adopter(from, type);
        final var mapped = adoptedMapping(from, type, isFlat);
        final var isPassed = isPassed(isFlat, value, content, ctx);
        return rule(source, value, content, passingOn(isFlat, isPassed, adopted, mapped));
    }

    @VisibleForTesting
    Codegen adoptedMapping(final Presence from, final Presence to, final boolean isFlat) {
        final var adopted = adopter(from, to);
        return isFlat ? to.flatMap().after(adopted) : adopted.after(from.map());
    }

    @VisibleForTesting
    Codegen adopter(final Presence from, final Presence to) {
        return from.getClass() == to.getClass() ? CodeContext::value : to.adopt(from);
    }

    @VisibleForTesting
    Rule rule(final TypeUse source, final TypeUse value, final TypeUse content, final Codegen codegen) {
        return Rule.of(PRESENT, "present", STEP, codegen, source(source), present(value, content));
    }
}
