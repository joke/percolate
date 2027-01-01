package io.github.joke.percolate.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.CodeContext;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.ContainerView;
import io.github.joke.percolate.spi.container.Presence;
import io.github.joke.percolate.spi.conversion.Answer;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.NOOP;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;
import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.conversion.Premise.member;
import static io.github.joke.percolate.spi.conversion.Premise.text;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.BUILD;
import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.type.Nullability.NULLABLE;
import static java.util.stream.Stream.concat;

// The default for a value that can be absent:
//
//   [coalesce] if the binding declares a defaultValue, over the argument of the target, which is the conversion of the
//   source: requireNonNullElse for a nullable value, and orElse for an Optional. The argument owns the declared source
//   (design D4 of change select-by-cost-only), so no route can ignore the default. A type with a form for texts gets a
//   literal; each other type gets the value that the text converts to (design D5 of change structure-by-type).
//
// Without a default, percolate itself explains an absent source (design D4 of change
// move-shared-decisions-into-engine).
@AutoService(Extension.class)
@NoArgsConstructor
public final class NullnessCrossing implements RuleStrategy {

    static final String DEFAULT_VALUE_KEY = "defaultValue";
    private static final String FALLBACK = "fallback";

    @Override
    public Stream<? extends Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().withNullness(NON_NULL);
        final var defaultInput = goal.option(DEFAULT_VALUE_KEY);
        final var raw = defaultInput.flatMap(DirectiveInput::getValue);
        if (raw.isEmpty()) {
            return Stream.empty();
        }
        final var presence = ctx.containerOf(target).filter(ContainerView::isPresence);
        return presence.isPresent()
                ? contentDefaults(target, presence.get(), raw.orElseThrow(), defaultInput.orElseThrow(), ctx)
                : defaults(target, raw.orElseThrow(), defaultInput.orElseThrow(), ctx);
    }

    // The default of a presence type is its content if it is empty. An absent container counts as an empty one.
    @VisibleForTesting
    Stream<Answer> contentDefaults(
            final TypeUse target,
            final ContainerView view,
            final String raw,
            final DirectiveInput input,
            final ResolveCtx ctx) {
        final var presence = (Presence) view.getContainer();
        if (presence.withDefault(CodeContext::value).isEmpty()) {
            return Stream.of(Refusal.of(
                            input.getSubject(),
                            "'defaultValue' cannot be applied: " + ctx.simpleName(target)
                                    + " cannot give a value if it is empty")
                    .correcting("Remove the defaultValue"));
        }
        final var content = view.element().withNullness(NON_NULL);
        final var refusal = cannotCoerce(input, raw, content, ctx);
        final var argument = member(ARGUMENT, target.withNullness(NULLABLE));
        return ctx.textForm(content)
                .map(form -> form.literal(raw, content, ctx)
                        .map(literal -> literalContent(presence, argument, literal, input))
                        .orElseGet(() -> Stream.of(refusal)))
                .orElseGet(() -> ctx.isReferenceType(content)
                        ? concat(
                                textContent(presence, argument, content, raw, input, ctx),
                                Stream.of(refusal.asFallback(true)))
                        : Stream.of(refusal));
    }

    @VisibleForTesting
    Refusal cannotCoerce(final DirectiveInput input, final String raw, final TypeUse type, final ResolveCtx ctx) {
        return Refusal.of(input.getSubject(), "cannot coerce '" + raw + "' to " + ctx.simpleName(type));
    }

    @VisibleForTesting
    Stream<Answer> literalContent(
            final Presence presence, final Premise argument, final CodeBlock literal, final DirectiveInput input) {
        return Stream.of(coalesceRule(TIE_BREAK, filled(presence, code -> literal), input, argument));
    }

    @VisibleForTesting
    Stream<Answer> textContent(
            final Presence presence,
            final Premise argument,
            final TypeUse content,
            final String raw,
            final DirectiveInput input,
            final ResolveCtx ctx) {
        final var string = ctx.typeNamed("java.lang.String").orElseThrow();
        final var text = text(FALLBACK, string, content, raw).deferred();
        return Stream.of(
                coalesceRule(TIE_BREAK, filled(presence, code -> code.value(FALLBACK)), input, argument, text));
    }

    // The argument, filled with the value if it or its content is absent. value reads its premise by name.
    @VisibleForTesting
    Codegen filled(final Presence presence, final Codegen value) {
        final var wrapped = presence.wrap().after(value);
        final Codegen present = code -> CodeBlock.of(
                "$T.requireNonNullElseGet($L, () -> $L)", Objects.class, code.value(ARGUMENT), wrapped.render(code));
        return presence.withDefault(value).orElseThrow().after(present);
    }

    @VisibleForTesting
    Stream<Answer> defaults(final TypeUse target, final String raw, final DirectiveInput input, final ResolveCtx ctx) {
        final var refusal = cannotCoerce(input, raw, target, ctx);
        final var value = ctx.isPrimitive(target) ? ctx.boxed(target) : target;
        return ctx.textForm(target)
                .map(form -> literalsOrRefusal(form, target, value, raw, input, refusal, ctx))
                .orElseGet(() -> textsOrRefusal(target, value, raw, input, refusal, ctx));
    }

    @VisibleForTesting
    Stream<Answer> literalsOrRefusal(
            final TextForm form,
            final TypeUse target,
            final TypeUse value,
            final String raw,
            final DirectiveInput input,
            final Refusal refusal,
            final ResolveCtx ctx) {
        return form.literal(raw, target, ctx)
                .map(literal -> literalDefaults(value, literal, input, ctx))
                .orElseGet(() -> Stream.of(refusal));
    }

    @VisibleForTesting
    Stream<Answer> textsOrRefusal(
            final TypeUse target,
            final TypeUse value,
            final String raw,
            final DirectiveInput input,
            final Refusal refusal,
            final ResolveCtx ctx) {
        if (!ctx.isReferenceType(target)) {
            return Stream.of(refusal);
        }
        return concat(textDefaults(value, raw, input, ctx), Stream.of(refusal.asFallback(true)));
    }

    // Both forms that can produce target: from a nullable value and from an Optional<T>.
    @VisibleForTesting
    Stream<Answer> literalDefaults(
            final TypeUse target, final CodeBlock literal, final DirectiveInput input, final ResolveCtx ctx) {
        final var nullable = coalesceRule(
                TIE_BREAK,
                code -> CodeBlock.of("$T.requireNonNullElse($L, $L)", Objects.class, code.value(), literal),
                input,
                member(ARGUMENT, target.withNullness(NULLABLE)));
        final var optional = optionalOf(target, ctx)
                .map(type -> coalesceRule(
                        NOOP,
                        code -> CodeBlock.of("$L$Z.orElse($L)", code.value(), literal),
                        input,
                        member(ARGUMENT, type)));
        return concat(Stream.of(nullable), optional.stream());
    }

    @VisibleForTesting
    Stream<Answer> textDefaults(
            final TypeUse target, final String raw, final DirectiveInput input, final ResolveCtx ctx) {
        final var string = ctx.typeNamed("java.lang.String").orElseThrow();
        // The code makes the fallback only if it needs it.
        final var text = text(FALLBACK, string, target, raw).deferred();
        final var nullable = coalesceRule(
                TIE_BREAK,
                code -> CodeBlock.of(
                        "$T.requireNonNullElseGet($L, () -> $L)",
                        Objects.class,
                        code.value(ARGUMENT),
                        code.value(FALLBACK)),
                input,
                member(ARGUMENT, target.withNullness(NULLABLE)),
                text);
        final var optional = optionalOf(target, ctx)
                .map(type -> coalesceRule(
                        NOOP,
                        code -> CodeBlock.of("$L$Z.orElseGet(() -> $L)", code.value(ARGUMENT), code.value(FALLBACK)),
                        input,
                        member(ARGUMENT, type),
                        text));
        return concat(Stream.of(nullable), optional.stream());
    }

    @VisibleForTesting
    Answer coalesceRule(
            final int weight, final Codegen codegen, final DirectiveInput defaultInput, final Premise... premises) {
        return Rule.of(BUILD, "coalesce", weight, codegen, premises).withConsumed(Set.of(defaultInput));
    }

    // Optional<element> for a reference element, or empty (no Optional of a primitive).
    @VisibleForTesting
    Optional<TypeUse> optionalOf(final TypeUse element, final ResolveCtx ctx) {
        return ctx.typeNamed("java.util.Optional", element);
    }
}
