package io.github.joke.percolate.spi.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Place;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.RuleStrategy;
import io.github.joke.percolate.spi.TextForm;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.builtins.text.FormChoice;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Premise.member;
import static io.github.joke.percolate.spi.Premise.text;
import static io.github.joke.percolate.spi.Rule.Kind.BUILD;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.NOOP;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;
import static java.util.stream.Stream.concat;

// The default for a value that can be absent:
//
//   [coalesce] if the binding declares a defaultValue, over the argument of the target, which is the conversion of the
//   source: requireNonNullElse for a nullable value, and orElse for an Optional. The argument owns the declared source
//   (design D4 of change select-by-cost-only), so no route can ignore the default. A type with a form for texts gets a
//   literal; each other type gets the value that the text converts to (design D5 of change structure-by-type).
//
//   a refusal if a declared target that accepts no absence has a source that can be absent, and no default. Percolate
//   never generates a check that throws, so the author must decide (design D9 of change make-nullness-explicit).
@AutoService(Extension.class)
@NoArgsConstructor
public final class NullnessCrossing implements RuleStrategy {

    static final String DEFAULT_VALUE_KEY = "defaultValue";
    private static final String FALLBACK = "fallback";

    private final FormChoice formChoice = new FormChoice();

    @Override
    public Stream<? extends Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().withNullness(NON_NULL);
        final var defaultInput = goal.option(DEFAULT_VALUE_KEY);
        final var raw = defaultInput.flatMap(DirectiveInput::getValue);
        if (raw.isEmpty()) {
            return contradiction(goal, ctx).stream();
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
        if (presence.withDefault(CodeBlock.of(""), CodeBlock.of("")).isEmpty()) {
            return Stream.of(Refusal.of(
                            input.getSubject(),
                            "'defaultValue' cannot be applied: " + ctx.simpleName(target.getType())
                                    + " cannot give a value if it is empty")
                    .correcting("Remove the defaultValue"));
        }
        final var content = view.element().withNullness(NON_NULL);
        final var refusal = cannotCoerce(input, raw, content.getType(), ctx);
        final var argument = member(ARGUMENT, target.withNullness(NULLABLE));
        return formChoice.choose(
                ctx.textFormsOf(content.getType()),
                content.getType(),
                input.getSubject(),
                ctx,
                clash -> clash,
                () -> ctx.isReferenceType(content.getType())
                        ? concat(
                                textContent(presence, argument, content, raw, input, ctx),
                                Stream.of(refusal.asFallback(true)))
                        : Stream.of(refusal),
                form -> form.literal(raw, content.getType(), ctx)
                        .map(literal -> literalContent(presence, argument, literal, input))
                        .orElseGet(() -> Stream.of(refusal)));
    }

    @VisibleForTesting
    Refusal cannotCoerce(final DirectiveInput input, final String raw, final TypeMirror type, final ResolveCtx ctx) {
        return Refusal.of(input.getSubject(), "cannot coerce '" + raw + "' to " + ctx.simpleName(type));
    }

    @VisibleForTesting
    Stream<Answer> literalContent(
            final Presence presence, final Premise argument, final CodeBlock literal, final DirectiveInput input) {
        return Stream.of(
                coalesceRule(TIE_BREAK, inputs -> filled(presence, inputs.single(), literal), input, argument));
    }

    @VisibleForTesting
    Stream<Answer> textContent(
            final Presence presence,
            final Premise argument,
            final TypeUse content,
            final String raw,
            final DirectiveInput input,
            final ResolveCtx ctx) {
        final var string =
                Optional.ofNullable(ctx.typeElementNamed("java.lang.String")).orElseThrow();
        final var text = text(FALLBACK, nonNull(string.asType()), content, raw).deferred();
        return Stream.of(coalesceRule(
                TIE_BREAK,
                inputs -> filled(presence, inputs.byName(ARGUMENT), inputs.byName(FALLBACK)),
                input,
                argument,
                text));
    }

    // The container of the source, or one with the value if the source is null or empty.
    @VisibleForTesting
    CodeBlock filled(final Presence presence, final CodeBlock container, final CodeBlock value) {
        final var present =
                CodeBlock.of("$T.requireNonNullElseGet($L, () -> $L)", Objects.class, container, presence.wrap(value));
        return presence.withDefault(present, value).orElseThrow();
    }

    // A type with a form gets a literal. Each other type gets its value from the text, which is a goal of its own.
    @VisibleForTesting
    Stream<Answer> defaults(final TypeUse target, final String raw, final DirectiveInput input, final ResolveCtx ctx) {
        final var refusal = cannotCoerce(input, raw, target.getType(), ctx);
        final var value = ctx.isPrimitive(target.getType()) ? nonNull(ctx.boxed(target.getType())) : target;
        return formChoice.choose(
                ctx.textFormsOf(target.getType()),
                target.getType(),
                input.getSubject(),
                ctx,
                clash -> clash,
                () -> textsOrRefusal(target, value, raw, input, refusal, ctx),
                form -> literalsOrRefusal(form, target, value, raw, input, refusal, ctx));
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
        return form.literal(raw, target.getType(), ctx)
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
        if (!ctx.isReferenceType(target.getType())) {
            return Stream.of(refusal);
        }
        return concat(textDefaults(value, raw, input, ctx), Stream.of(refusal.asFallback(true)));
    }

    // Why the source does not feed the declared target: it can be absent, or a type argument has a different nullness.
    @VisibleForTesting
    Optional<Answer> contradiction(final Goal goal, final ResolveCtx ctx) {
        return goal.source()
                .flatMap(source -> absence(goal, source, ctx).or(() -> differentParts(source, goal.target(), ctx)));
    }

    // Only a target that the author declared states the contradiction.
    @VisibleForTesting
    Answer declared(final Function<Place, String> text, final Function<Place, String> advice) {
        return Refusal.at(place -> place.isDeclared() ? Optional.of(text.apply(place)) : Optional.empty())
                .correcting(advice);
    }

    @VisibleForTesting
    Optional<Answer> absence(final Goal goal, final TypeUse source, final ResolveCtx ctx) {
        if (acceptsAbsence(goal.target(), ctx) || !source.canBeAbsent(ctx)) {
            return Optional.empty();
        }
        final var method = "'" + goal.target().text() + " convert(" + source.text() + " source)'";
        return Optional.of(declared(
                place -> message(place.description(), source.isNullable()),
                place -> solution(place.isElement(), method)));
    }

    // An empty sequence does not stand for an absent value.
    @VisibleForTesting
    boolean acceptsAbsence(final TypeUse target, final ResolveCtx ctx) {
        return target.isNullable()
                || ctx.containerOf(target).filter(ContainerView::isPresence).isPresent();
    }

    // A raw type has no arguments, so there is nothing to compare.
    @VisibleForTesting
    boolean hasNoParts(final TypeUse source, final TypeUse demanded) {
        return source.getArguments().isEmpty() || demanded.getArguments().isEmpty();
    }

    // The types are equal for Java, and only the nullness of a type argument is different. It is reported if no
    // element mapping and no method solves the difference.
    @VisibleForTesting
    Optional<Answer> differentParts(final TypeUse source, final TypeUse demanded, final ResolveCtx ctx) {
        if (hasNoParts(source, demanded)
                || !ctx.isAssignable(source.getType(), demanded.getType())
                || ctx.fits(source.withNullness(demanded.getNullness()), demanded)) {
            return Optional.empty();
        }
        return Optional.of(declared(
                place -> "the source of " + place.description() + " has the type " + source.text()
                        + ", but the target has the type " + demanded.text(),
                place -> "Declare the same nullness, or add a method that converts it"));
    }

    @VisibleForTesting
    String message(final String target, final boolean isNullable) {
        return "the source of " + target + " can be " + (isNullable ? "null" : "empty") + ", but the target is not"
                + " @Nullable";
    }

    @VisibleForTesting
    String solution(final boolean isElement, final String method) {
        return "Make the target @Nullable, " + defaultSolution(isElement) + "or add a method such as " + method;
    }

    // A default belongs to a binding, so an element has none.
    @VisibleForTesting
    String defaultSolution(final boolean isElement) {
        return isElement ? "" : "declare a defaultValue in @Map, ";
    }

    // Both forms that can produce target: from a nullable value and from an Optional<T>.
    @VisibleForTesting
    Stream<Answer> literalDefaults(
            final TypeUse target, final CodeBlock literal, final DirectiveInput input, final ResolveCtx ctx) {
        final var nullable = coalesceRule(
                TIE_BREAK,
                inputs -> CodeBlock.of("$T.requireNonNullElse($L, $L)", Objects.class, inputs.single(), literal),
                input,
                member(ARGUMENT, target.withNullness(NULLABLE)));
        final var optional = optionalOf(target, ctx)
                .map(type -> coalesceRule(
                        NOOP,
                        inputs -> CodeBlock.of("$L$Z.orElse($L)", inputs.single(), literal),
                        input,
                        member(ARGUMENT, type)));
        return concat(Stream.of(nullable), optional.stream());
    }

    @VisibleForTesting
    Stream<Answer> textDefaults(
            final TypeUse target, final String raw, final DirectiveInput input, final ResolveCtx ctx) {
        final var string =
                Optional.ofNullable(ctx.typeElementNamed("java.lang.String")).orElseThrow();
        // The code makes the fallback only if it needs it.
        final var text = text(FALLBACK, nonNull(string.asType()), target, raw).deferred();
        final var nullable = coalesceRule(
                TIE_BREAK,
                inputs -> CodeBlock.of(
                        "$T.requireNonNullElseGet($L, () -> $L)",
                        Objects.class,
                        inputs.byName(ARGUMENT),
                        inputs.byName(FALLBACK)),
                input,
                member(ARGUMENT, target.withNullness(NULLABLE)),
                text);
        final var optional = optionalOf(target, ctx)
                .map(type -> coalesceRule(
                        NOOP,
                        inputs -> CodeBlock.of(
                                "$L$Z.orElseGet(() -> $L)", inputs.byName(ARGUMENT), inputs.byName(FALLBACK)),
                        input,
                        member(ARGUMENT, type),
                        text));
        return concat(Stream.of(nullable), optional.stream());
    }

    @VisibleForTesting
    Answer coalesceRule(
            final int weight,
            final OperationCodegen codegen,
            final DirectiveInput defaultInput,
            final Premise... premises) {
        return Rule.of(BUILD, "coalesce", weight, codegen, premises).withConsumed(Set.of(defaultInput));
    }

    // Optional<element> for a reference element, or empty (no Optional of a primitive).
    @VisibleForTesting
    Optional<TypeUse> optionalOf(final TypeUse element, final ResolveCtx ctx) {
        final var optionalElement = ctx.typeElementNamed("java.util.Optional");
        if (optionalElement == null) {
            return Optional.empty();
        }
        return Optional.of(nonNull(ctx.declaredType(optionalElement, element.getType()), element));
    }
}
