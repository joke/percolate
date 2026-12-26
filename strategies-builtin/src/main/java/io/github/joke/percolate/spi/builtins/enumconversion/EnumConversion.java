package io.github.joke.percolate.spi.builtins.enumconversion;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.BodyCodegen;
import io.github.joke.percolate.spi.BodyRenderContext;
import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.SwitchStyle;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.builtins.Labels;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.SourceVersion;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.CompilerOption.oneOf;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.Rule.statements;
import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.SwitchStyle.AUTO;
import static io.github.joke.percolate.spi.SwitchStyle.CLASSIC;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.EXPENSIVE;
import static io.github.joke.percolate.spi.builtins.Labels.simple;
import static java.lang.Integer.parseInt;
import static java.lang.String.join;
import static java.util.Locale.ROOT;
import static java.util.stream.Collectors.toUnmodifiableList;

// Converts an enum to an enum with a switch over the constants of the source (design D1/D3/D4/D6 of change
// add-enum-mapping). A constant goes to the constant of the same name, and an @MapEnum entry wins over the name. A
// source
// that is no enum, or has a constant without a target, is refused. The rule gives the whole method body: a classic
// switch
// statement or a switch expression, as the effective SwitchStyle says.
//
// The weight is high: a conversion method of the author for the same types (through MethodCallBridge) is cheaper and
// wins.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class EnumConversion implements ExpansionStrategy {

    static final String ENUM_KEY = "@MapEnum";
    private static final String SOURCE_PART = "source";
    private static final String TARGET_PART = "target";

    // The processor-option key this strategy reads through the generic ResolveCtx.option(…) seam. Declared here,
    // in the feature that owns the option's meaning, rather than in a core class.
    private static final String SWITCH_STYLE_OPTION = "percolate.switch.style";

    // The first Java version with switch expressions. It is a number: SourceVersion has no constant RELEASE_14 on a
    // compiler of a JDK below 14. The number of SourceVersion.RELEASE_n is the end of its name.
    private static final int SWITCH_EXPRESSIONS = 14;

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().getType();
        if (!ctx.isEnum(target)) {
            return Stream.empty();
        }
        final var overrides = goal.options(ENUM_KEY);
        return goal.source().stream()
                .map(source -> source.withNullness(NON_NULL))
                .flatMap(source -> answers(source, target, overrides, ctx));
    }

    // Each override that names no constant, or a source constant for the second time, is refused at its own place.
    @Override
    public Stream<CompilerOption> options() {
        return Stream.of(oneOf(SWITCH_STYLE_OPTION, "AUTO", "CLASSIC", "ARROW"));
    }

    @VisibleForTesting
    Stream<Answer> answers(
            final TypeUse source, final TypeMirror target, final List<DirectiveInput> overrides, final ResolveCtx ctx) {
        // Only an enum has this conversion; for a different source there is nothing to say.
        if (!ctx.isEnum(source.getType())) {
            return Stream.empty();
        }
        final var wrong = wrongOverrides(source.getType(), target, overrides, ctx);
        return wrong.isEmpty()
                ? Stream.of(refusalOf(source.getType(), ctx, target, overrides)
                        .orElseGet(() -> conversion(source, target, overrides, ctx)))
                : wrong.stream();
    }

    @VisibleForTesting
    List<Answer> wrongOverrides(
            final TypeMirror source,
            final TypeMirror target,
            final List<DirectiveInput> overrides,
            final ResolveCtx ctx) {
        if (overrides.isEmpty()) {
            return List.of();
        }
        final var sourceConstants = enumConstantNames(ctx, source);
        final var targetConstants = enumConstantNames(ctx, target);
        final var seen = new HashSet<String>();
        final var refusals = new ArrayList<Answer>();
        overrides.forEach(override -> refusals.addAll(wrongOverride(
                override, ctx.simpleName(source), ctx.simpleName(target), sourceConstants, targetConstants, seen)));
        return refusals;
    }

    // What is wrong with one @MapEnum: a constant that does not exist, or a source constant that is declared before.
    @VisibleForTesting
    List<Answer> wrongOverride(
            final DirectiveInput override,
            final String source,
            final String target,
            final List<String> sourceConstants,
            final List<String> targetConstants,
            final Set<String> seen) {
        final var from = override.member(SOURCE_PART).orElseThrow();
        final var to = override.member(TARGET_PART).orElseThrow();
        final var refusals = new ArrayList<Answer>();
        unknown(override, from, source, sourceConstants).ifPresent(refusals::add);
        unknown(override, to, target, targetConstants).ifPresent(refusals::add);
        if (!seen.add(from)) {
            refusals.add(Refusal.of(
                    override.getSubject(),
                    "@MapEnum declares the source constant " + from + " two times. Remove one of them"));
        }
        return refusals;
    }

    @VisibleForTesting
    Optional<Answer> unknown(
            final DirectiveInput override, final String name, final String type, final List<String> constants) {
        return constants.contains(name)
                ? Optional.empty()
                : Optional.of(Refusal.of(
                        override.getSubject(),
                        "@MapEnum names " + name + ", and " + type + " has no such constant. It has "
                                + join(", ", constants)));
    }

    @VisibleForTesting
    Answer conversion(
            final TypeUse source, final TypeMirror target, final List<DirectiveInput> overrides, final ResolveCtx ctx) {
        final var constants = enumConstantNames(ctx, source.getType());
        final var mapping = buildMapping(constants, enumConstantNames(ctx, target), overrides);
        final BodyCodegen codegen = context -> render(context, target, constants, mapping, ctx);
        return statements(CONVERT, "enum" + Labels.ARROW + simple(target), EXPENSIVE, codegen, Premise.source(source))
                .withConsumed(Set.copyOf(overrides));
    }

    // Why source has no conversion to target, or empty if each constant of source has a target.
    @VisibleForTesting
    Optional<Answer> refusalOf(
            final TypeMirror source,
            final ResolveCtx ctx,
            final TypeMirror target,
            final List<DirectiveInput> overrides) {
        final var sourceConstants = enumConstantNames(ctx, source);
        final var mapping = buildMapping(sourceConstants, enumConstantNames(ctx, target), overrides);
        final var uncovered = sourceConstants.stream()
                .filter(constant -> !mapping.containsKey(constant))
                .collect(toUnmodifiableList());
        return uncovered.isEmpty()
                ? Optional.empty()
                : Optional.of(Refusal.of(
                        none(),
                        "no constant of " + ctx.simpleName(target) + " for the source constant(s) "
                                + join(", ", uncovered) + ". Add a @MapEnum for each"));
    }

    // Renders the whole method body: a switch over the source enum, form chosen by the effective style.
    @VisibleForTesting
    CodeBlock render(
            final BodyRenderContext context,
            final TypeMirror target,
            final List<String> sourceConstants,
            final Map<String, String> mapping,
            final ResolveCtx ctx) {
        return resolveStyle(ctx.option(SWITCH_STYLE_OPTION), context.sourceVersion()) == SwitchStyle.ARROW
                ? renderArrow(context.single(), target, sourceConstants, mapping)
                : renderClassic(context.single(), target, sourceConstants, mapping);
    }

    // AUTO resolves against the target SourceVersion: arrow for Java 14+, else classic. The raw option value is
    // parsed here, in the strategy that owns the option's meaning — the seam hands over a plain String.
    @VisibleForTesting
    SwitchStyle resolveStyle(final Optional<String> configured, final SourceVersion sourceVersion) {
        final var style = parseStyle(configured);
        if (style != AUTO) {
            return style;
        }
        final var number = parseInt(sourceVersion.name().substring("RELEASE_".length()));
        return number >= SWITCH_EXPRESSIONS ? SwitchStyle.ARROW : CLASSIC;
    }

    // An absent switch.style is AUTO. The processor refuses a value that this strategy does not declare.
    @VisibleForTesting
    SwitchStyle parseStyle(final Optional<String> configured) {
        return configured.map(this::toStyle).orElse(AUTO);
    }

    @VisibleForTesting
    SwitchStyle toStyle(final String raw) {
        try {
            return SwitchStyle.valueOf(raw.toUpperCase(ROOT));
        } catch (final IllegalArgumentException e) {
            return AUTO;
        }
    }

    // Same-name matches first, then @MapEnum overrides — which take precedence over a coincidental match.
    @VisibleForTesting
    Map<String, String> buildMapping(
            final List<String> sourceConstants,
            final List<String> targetConstants,
            final List<DirectiveInput> overrides) {
        final var targetSet = Set.copyOf(targetConstants);
        final var mapping = new LinkedHashMap<String, String>();
        for (final var constant : sourceConstants) {
            if (targetSet.contains(constant)) {
                mapping.put(constant, constant);
            }
        }
        overrides.forEach(override -> mapping.put(
                override.member(SOURCE_PART).orElseThrow(),
                override.member(TARGET_PART).orElseThrow()));
        return mapping;
    }

    // A modern switch expression with no default: javac's own exhaustiveness check rejects a gap.
    @VisibleForTesting
    CodeBlock renderArrow(
            final CodeBlock sourceExpr,
            final TypeMirror target,
            final List<String> sourceConstants,
            final Map<String, String> mapping) {
        final var builder =
                CodeBlock.builder().add("return switch ($L) {\n", sourceExpr).indent();
        sourceConstants.stream()
                .filter(mapping::containsKey)
                .forEach(constant -> builder.addStatement("case $L -> $T.$L", constant, target, mapping.get(constant)));
        return builder.unindent().add("};\n").build();
    }

    // A classic switch statement: .sourceBound guarantees every source constant is already covered.
    @VisibleForTesting
    CodeBlock renderClassic(
            final CodeBlock sourceExpr,
            final TypeMirror target,
            final List<String> sourceConstants,
            final Map<String, String> mapping) {
        final var builder =
                CodeBlock.builder().add("switch ($L) {\n", sourceExpr).indent();
        for (final var constant : sourceConstants) {
            builder.add("case $L:\n", constant)
                    .indent()
                    .addStatement("return $T.$L", target, mapping.get(constant))
                    .unindent();
        }
        builder.add("default:\n")
                .indent()
                .addStatement("throw new $T($S)", IllegalStateException.class, "Unexpected enum constant")
                .unindent();
        return builder.unindent().add("}\n").build();
    }

    // type's declared enum constants, in declaration order; empty when type has no backing element.
    @VisibleForTesting
    List<String> enumConstantNames(final ResolveCtx ctx, final TypeMirror type) {
        return ctx.members(nonNull(type))
                .filter(member -> member.getKind() == Member.Kind.ENUM_CONSTANT)
                .map(Member::getName)
                .collect(toUnmodifiableList());
    }
}
