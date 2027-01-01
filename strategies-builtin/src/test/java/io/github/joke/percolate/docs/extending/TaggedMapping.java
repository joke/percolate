package io.github.joke.percolate.docs.extending;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Weights;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.conversion.Goal;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.conversion.RuleStrategy;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.stream.Stream;

import static io.github.joke.percolate.spi.code.Codegen.statements;

// tag::strategy[]
// Maps the value of a Tagged<S> to a Tagged<T> and keeps the tag. The code is a complete method body.
public final class TaggedMapping implements RuleStrategy {

    private static final String TAGGED = "examples.extending.Tagged";
    private static final ClassName TAGGED_NAME = ClassName.get("examples.extending", "Tagged");

    @Override
    public Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        final var target = goal.target();
        final var source = goal.source().filter(type -> isTagged(type, ctx));
        if (source.isEmpty() || !isTagged(target, ctx)) {
            return Stream.empty();
        }
        final var content = Premise.present(source.orElseThrow().argument(0), target.argument(0));
        return Stream.of(Rule.of(
                Rule.Kind.CONVERT, "tagged", Weights.STEP, code(), Premise.source(source.orElseThrow()), content));
    }

    boolean isTagged(final TypeUse type, final ResolveCtx ctx) {
        return TAGGED.equals(ctx.qualifiedName(type));
    }

    Codegen code() {
        return statements(code -> {
            // The variable of the body is read with this code, so it needs no lambda.
            final var body = code.body("content", CodeBlock.of("$L.value()", code.value()));
            return CodeBlock.builder()
                    .add(body.declarations())
                    .addStatement("return $T.of($L.tag(), $L)", TAGGED_NAME, code.value(), body.value())
                    .build();
        });
    }
}
// end::strategy[]
