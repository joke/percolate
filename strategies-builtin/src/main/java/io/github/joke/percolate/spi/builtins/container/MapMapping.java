package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.RuleStrategy;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.each;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.Kind.EACH;
import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.Weights.STEP;

// Maps a map entry by entry: each key and each value is converted on its own, and the result is a new map of the class
// that the target type selects. A map is not a container, because it has two contents.
//
// A target whose class cannot be created is refused, and a method of the author must give it.
@AutoService(Extension.class)
@NoArgsConstructor
public final class MapMapping implements RuleStrategy {

    private final MapCreation creation = new MapCreation();
    private final MapLimits limits = new MapLimits();
    private final Wildcards wildcards = new Wildcards();
    private final Unmodifiables unmodifiables = new Unmodifiables();

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().withNullness(NON_NULL);
        return goal.source().flatMap(source -> asMap(source, ctx)).stream()
                .flatMap(from -> asMap(target, ctx).stream().map(to -> answer(from, target, to, ctx)));
    }

    // The use of Map that the type has, with its key and its value. A raw map has none.
    @VisibleForTesting
    Optional<TypeUse> asMap(final TypeUse use, final ResolveCtx ctx) {
        return Optional.ofNullable(ctx.typeElementNamed("java.util.Map"))
                .flatMap(map -> ctx.asSuper(use, map))
                .filter(map -> !map.getArguments().isEmpty());
    }

    @VisibleForTesting
    Answer answer(final TypeUse from, final TypeUse target, final TypeUse to, final ResolveCtx ctx) {
        return creation.of(target, wildcards.targetContent(to.argument(0), ctx).getType(), ctx)
                .<Answer>map(created -> rule(from, targetContent(target, to, ctx), created, finish(target, ctx), ctx))
                .orElseGet(() -> refusal(from, target, ctx));
    }

    // The goal of the key and of the value, and the warnings of the class that the step creates.
    @VisibleForTesting
    Rule rule(
            final TypeUse from,
            final Result target,
            final MapCreation.Created created,
            final UnaryOperator<CodeBlock> finished,
            final ResolveCtx ctx) {
        final var rule = Rule.of(
                EACH,
                "entries",
                STEP,
                new MapEntries(target.getType(), created.getSupplier(), finished),
                source(from),
                each("key", wildcards.sourceContent(from.argument(0), ctx), target.getKey()),
                each("value", wildcards.sourceContent(from.argument(1), ctx), target.getValue()));
        return limits.warned(rule, created.getClassName(), target.getKey(), target.getValue(), ctx);
    }

    // What happens to the collected map: a target that is marked as unmodifiable gets a wrapper.
    @VisibleForTesting
    UnaryOperator<CodeBlock> finish(final TypeUse target, final ResolveCtx ctx) {
        return collected -> unmodifiables.applied(target, collected, ctx);
    }

    // The type that the code creates, with its key and its value.
    @VisibleForTesting
    Result targetContent(final TypeUse target, final TypeUse map, final ResolveCtx ctx) {
        return new Result(
                wildcards.writable(target, ctx),
                wildcards.targetContent(map.argument(0), ctx),
                wildcards.targetContent(map.argument(1), ctx));
    }

    @VisibleForTesting
    Refusal refusal(final TypeUse from, final TypeUse target, final ResolveCtx ctx) {
        final var wildcard = target.getArguments().stream().anyMatch(argument -> wildcards.isWildcard(argument, ctx))
                ? ", or write a type argument in place of each wildcard"
                : "";
        return Refusal.of(
                        none(),
                        "percolate cannot create " + target.text()
                                + ": it creates the map interfaces of the JDK, an EnumMap, and a class with a"
                                + " constructor without parameters that the generated class can call")
                .correcting(
                        "Add a method such as '" + target.text() + " convert(" + from.text() + " source)'" + wildcard);
    }

    // The type of the result as the code writes it, and the types of its key and its value.
    @Value
    static class Result {
        TypeMirror type;
        TypeUse key;
        TypeUse value;
    }
}
