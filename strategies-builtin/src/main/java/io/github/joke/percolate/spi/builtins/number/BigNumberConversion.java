package io.github.joke.percolate.spi.builtins.number;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Conversion;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.ResolveCtx;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Weights.LAST_RESORT;
import static io.github.joke.percolate.spi.builtins.Labels.conversion;
import static java.util.stream.Stream.concat;
import static javax.lang.model.type.TypeKind.DOUBLE;
import static javax.lang.model.type.TypeKind.FLOAT;
import static javax.lang.model.type.TypeKind.LONG;

// A number to BigInteger and BigDecimal (design D7 of change add-text-conversions). Each step is a last resort, so
// every route through methods of the author wins. A smaller integer reaches long first, which is total. A float has its
// own step: through double, 0.1f would become 0.10000000149011612. NaN and infinity have no BigDecimal, so the steps
// from a floating point number are partial.
@AutoService(ExpansionStrategy.class)
@NoArgsConstructor
public final class BigNumberConversion extends Conversion {

    private static final ClassName INTEGER = ClassName.get(BigInteger.class);
    private static final ClassName DECIMAL = ClassName.get(BigDecimal.class);

    @Override
    @VisibleForTesting
    protected Stream<Step> conversions(final TypeMirror target, final ResolveCtx ctx) {
        if (ctx.isType(target, BigInteger.class.getName())) {
            return Stream.of(step(ctx.primitiveType(LONG), target, CodeBlock.of("$T.valueOf", INTEGER), false));
        }
        if (ctx.isType(target, BigDecimal.class.getName())) {
            return decimals(target, ctx);
        }
        return Stream.empty();
    }

    @VisibleForTesting
    Stream<Step> decimals(final TypeMirror target, final ResolveCtx ctx) {
        final var valueOf = CodeBlock.of("$T.valueOf", DECIMAL);
        final var constructor = CodeBlock.of("new $T", DECIMAL);
        final var integers = Stream.ofNullable(ctx.typeElementNamed(BigInteger.class.getName()))
                .map(element -> step(element.asType(), target, constructor, false));
        final var numbers = Stream.of(
                step(ctx.primitiveType(LONG), target, valueOf, false),
                step(ctx.primitiveType(DOUBLE), target, valueOf, true),
                floatStep(ctx.primitiveType(FLOAT), target));
        return concat(numbers, integers);
    }

    @VisibleForTesting
    Step step(final TypeMirror from, final TypeMirror target, final CodeBlock call, final boolean partial) {
        final OperationCodegen codegen = inputs -> CodeBlock.of("$L($L)", call, inputs.single());
        return new Step(from, conversion(from, target), LAST_RESORT, codegen, partial);
    }

    @VisibleForTesting
    Step floatStep(final TypeMirror from, final TypeMirror target) {
        final OperationCodegen codegen =
                inputs -> CodeBlock.of("new $T($T.toString($L))", DECIMAL, ClassName.get(Float.class), inputs.single());
        return new Step(from, conversion(from, target), LAST_RESORT, codegen, true);
    }
}
