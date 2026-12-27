package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import lombok.NoArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Premise.each;
import static io.github.joke.percolate.spi.Premise.source;
import static io.github.joke.percolate.spi.Rule.entries;
import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;
import static java.util.stream.Collectors.toUnmodifiableList;
import static javax.lang.model.type.TypeKind.WILDCARD;

// Maps a map entry by entry: each key and each value is converted on its own, and the result is a new map of the class
// that the target type selects. A map is not a container, because it has two contents.
//
// A target whose class cannot be created is refused, and a method of the author must give it.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class MapMapping implements ExpansionStrategy {

    private final MapCreation creation = new MapCreation();
    private final MapLimits limits = new MapLimits();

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
        return creation.of(target, targetContent(to.argument(0), ctx).getType(), ctx)
                .<Answer>map(created -> rule(from, targetContent(target, to, ctx), created, ctx))
                .orElseGet(() -> refusal(from, target, ctx));
    }

    // The goal of the key and of the value, and the warnings of the class that the step creates.
    @VisibleForTesting
    Rule rule(final TypeUse from, final Result target, final MapCreation.Created created, final ResolveCtx ctx) {
        final var rule = entries(
                "entries",
                STEP,
                new MapEntries(target.getType(), created.getSupplier()),
                source(from),
                each("key", sourceContent(from.argument(0), ctx), target.getKey()),
                each("value", sourceContent(from.argument(1), ctx), target.getValue()));
        return limits.warned(rule, created.getClassName(), target.getKey(), target.getValue(), ctx);
    }

    // The type that the code creates, with its key and its value.
    @VisibleForTesting
    Result targetContent(final TypeUse target, final TypeUse map, final ResolveCtx ctx) {
        return new Result(
                writable(target, ctx), targetContent(map.argument(0), ctx), targetContent(map.argument(1), ctx));
    }

    // The target with each wildcard replaced by its bound, because put accepts no wildcard.
    @VisibleForTesting
    TypeMirror writable(final TypeUse target, final ResolveCtx ctx) {
        if (target.getArguments().stream().noneMatch(argument -> isWildcard(argument, ctx))) {
            return target.getType();
        }
        final var arguments = target.getArguments().stream()
                .map(argument -> targetContent(argument, ctx).getType())
                .collect(toUnmodifiableList());
        return ctx.declaredType(
                ctx.asTypeElement(target.getType()).orElseThrow(), arguments.toArray(TypeMirror[]::new));
    }

    @VisibleForTesting
    boolean isWildcard(final TypeUse use, final ResolveCtx ctx) {
        return ctx.kind(use.getType()) == WILDCARD;
    }

    // What can be read from a part of the source: Object for a part that names no upper bound.
    @VisibleForTesting
    TypeUse sourceContent(final TypeUse use, final ResolveCtx ctx) {
        if (!isWildcard(use, ctx)) {
            return use;
        }
        return ((WildcardType) use.getType()).getExtendsBound() == null ? object(use, ctx) : use.argument(0);
    }

    // What can be put into a part of the target: the bound, or Object without one.
    @VisibleForTesting
    TypeUse targetContent(final TypeUse use, final ResolveCtx ctx) {
        if (!isWildcard(use, ctx)) {
            return use;
        }
        return use.getArguments().isEmpty() ? object(use, ctx) : use.argument(0);
    }

    @VisibleForTesting
    TypeUse object(final TypeUse wildcard, final ResolveCtx ctx) {
        final var object =
                Optional.ofNullable(ctx.typeElementNamed("java.lang.Object")).orElseThrow();
        return nonNull(object.asType()).withNullness(wildcard.getNullness());
    }

    @VisibleForTesting
    Refusal refusal(final TypeUse from, final TypeUse target, final ResolveCtx ctx) {
        final var wildcard = target.getArguments().stream().anyMatch(argument -> isWildcard(argument, ctx))
                ? ", or write a type argument in place of each wildcard"
                : "";
        return Refusal.of(
                none(),
                "percolate cannot create " + target.text() + ": it creates the map interfaces of the JDK, an EnumMap,"
                        + " and a class with a constructor without parameters that the generated class can call. Add a"
                        + " method such as '" + target.text() + " convert(" + from.text() + " source)'" + wildcard);
    }

    // The type of the result as the code writes it, and the types of its key and its value.
    @Value
    static class Result {
        TypeMirror type;
        TypeUse key;
        TypeUse value;
    }
}
