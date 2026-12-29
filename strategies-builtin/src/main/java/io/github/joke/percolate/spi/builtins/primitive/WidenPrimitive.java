package io.github.joke.percolate.spi.builtins.primitive;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.builtins.AuthorMethods;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.builtins.Labels.conversion;
import static javax.lang.model.type.TypeKind.BYTE;
import static javax.lang.model.type.TypeKind.CHAR;
import static javax.lang.model.type.TypeKind.DOUBLE;
import static javax.lang.model.type.TypeKind.FLOAT;
import static javax.lang.model.type.TypeKind.LONG;
import static javax.lang.model.type.TypeKind.SHORT;

// Widening primitive conversion (JLS 5.1.2), authored target-to-source: a primitive target consumes each strictly
// narrower primitive that widens to it, each a single unary conversion with an explicit cast. The lattice
// (consumes-direction) is held as data. boolean appears nowhere (no widening); char is a source only. The three
// precision-losing IEEE legs (int → float, long → float, long → double) are included, matching javac's
// implicit-assignment behaviour. The engine composes cross-domain chains (e.g. Integer → long as unbox-then-widen)
// through deduped intermediate Values.
//
// A text is parsed into the target type itself. If percolate has no such parse, because the author has a method for the
// pair or the type has two forms, a narrower type is not parsed and widened instead. Only a method of the author can
// then give the narrower value of a text (change add-text-conversions).
@AutoService(Extension.class)
@NoArgsConstructor
public final class WidenPrimitive implements ExpansionStrategy {

    private static final Map<TypeKind, Set<TypeKind>> WIDENS_FROM = Map.of(
            SHORT,
            Set.of(BYTE),
            TypeKind.INT,
            Set.of(BYTE, SHORT, CHAR),
            LONG,
            Set.of(BYTE, SHORT, CHAR, TypeKind.INT),
            FLOAT,
            Set.of(BYTE, SHORT, CHAR, TypeKind.INT, LONG),
            DOUBLE,
            Set.of(BYTE, SHORT, CHAR, TypeKind.INT, LONG, FLOAT));

    private static final int ONE = 1;

    private final AuthorMethods authorMethods = new AuthorMethods();

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target().getType();
        final var narrower = WIDENS_FROM.get(ctx.kind(target));
        if (narrower == null) {
            return Stream.empty();
        }
        return narrower.stream()
                .map(ctx::primitiveType)
                .filter(from -> !replacesParse(goal, from, ctx))
                .map(from -> wideningStep(from, target));
    }

    // Whether the widening would give a parsed text for a target that percolate does not parse itself.
    @VisibleForTesting
    boolean replacesParse(final Goal goal, final TypeMirror from, final ResolveCtx ctx) {
        final var target = goal.target().getType();
        return goal.source()
                .filter(source -> ctx.isType(source.getType(), String.class.getName()))
                .filter(source -> !authorMethods.gives(from, ctx))
                .filter(source -> authorMethods.converts(source.getType(), target, ctx)
                        || ctx.textFormsOf(target).size() > ONE)
                .isPresent();
    }

    @VisibleForTesting
    Rule wideningStep(final TypeMirror from, final TypeMirror target) {
        final OperationCodegen codegen = inputs -> CodeBlock.of("($T) $L", target, inputs.single());
        return Rule.of(CONVERT, conversion(from, target), STEP, codegen, Premise.from(nonNull(from)));
    }
}
