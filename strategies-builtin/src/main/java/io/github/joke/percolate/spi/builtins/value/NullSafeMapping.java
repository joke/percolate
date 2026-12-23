package io.github.joke.percolate.spi.builtins.value;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.DeclaredSource;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.Offer;
import io.github.joke.percolate.spi.OperationSpec;
import io.github.joke.percolate.spi.ProduceDemand;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ScopeCodegen;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.ChildScopeSpec.withOwnerBinding;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.OperationSpec.mapping;
import static io.github.joke.percolate.spi.Port.byTypeOrDecline;
import static io.github.joke.percolate.spi.Weights.CONTAINER;
import static io.github.joke.percolate.spi.Weights.TIE_BREAK;

// The null-safe mapping of a source that can be absent to a nullable target. It is for a nullable value what
// Optional.map
// is for an Optional: the content converts the value that is present, and an absent value gives null.
//
// The source of the content is never null, so the content starts no second mapping of the same source. A target of
// unknown nullness gets no offer: it would accept null where an empty container is possible.
//
// The mapping of an Optional weighs slightly more than Optional.map alone, so a default is applied with orElse, and
// slightly less than orElse(null) followed by a conversion, so the conversion runs only for a value that is present. If
// the present value already has the target type, orElse(null) alone is the better code, so the mapping weighs more.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class NullSafeMapping implements ExpansionStrategy {

    private static final String SOURCE_ROLE = "source";
    private static final int CONVERSION = CONTAINER + TIE_BREAK;
    private static final int IDENTITY = CONTAINER + 3 * TIE_BREAK;
    private static final ScopeCodegen NULLABLE_VALUE = (operand, var, body) ->
            CodeBlock.of("$T.ofNullable($L)$Z.map($N -> $L)$Z.orElse(null)", Optional.class, operand, var, body);
    private static final ScopeCodegen OPTIONAL_VALUE =
            (operand, var, body) -> CodeBlock.of("$L$Z.map($N -> $L)$Z.orElse(null)", operand, var, body);

    @Override
    public Stream<Offer> expand(final ProduceDemand demand, final ResolveCtx ctx) {
        if (demand.targetNullness() != NULLABLE) {
            return Stream.empty();
        }
        return demand
                .source()
                .filter(source -> source.canBeAbsent(ctx))
                .map(source -> mappingOf(source, demand.targetType(), ctx))
                .map(Offer::of)
                .stream();
    }

    @VisibleForTesting
    OperationSpec mappingOf(final DeclaredSource source, final TypeMirror target, final ResolveCtx ctx) {
        final var type = source.getType();
        if (source.getNullness() == NULLABLE) {
            return nullSafe("nullSafe", NULLABLE_VALUE, CONTAINER, type, NULLABLE, type, target);
        }
        final var present = ctx.typeArgument(type, 0);
        final var weight = ctx.isSameType(present, target) ? IDENTITY : CONVERSION;
        return nullSafe("map(…).orElse(null)", OPTIONAL_VALUE, weight, type, NON_NULL, present, target);
    }

    @VisibleForTesting
    OperationSpec nullSafe(
            final String label,
            final ScopeCodegen codegen,
            final int weight,
            final TypeMirror source,
            final Nullability sourceNullness,
            final TypeMirror present,
            final TypeMirror target) {
        return mapping(
                label,
                codegen,
                weight,
                List.of(byTypeOrDecline(SOURCE_ROLE, source, sourceNullness)),
                target,
                NULLABLE,
                withOwnerBinding(present, target));
    }
}
