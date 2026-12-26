package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Stream.concat;

// One value of the generated code: the result of a step, a parameter, or the variable of a lambda. Equality is
// identity: a value that two steps use is one local variable.
@Getter
@RequiredArgsConstructor
public final class Expr {

    private final TypeUse type;

    // The name of the target or of the source segment, for a local variable or a parameter.
    private final String name;

    private final Optional<Step> step;

    // This value and each value that it needs, also in a lambda.
    public Stream<Expr> values() {
        return concat(Stream.of(this), step.stream().flatMap(used -> concat(
                        used.getOperands().stream(),
                        used.getBody().stream().flatMap(body -> Stream.of(body.getVariable(), body.getResult())))
                .flatMap(Expr::values)));
    }

    // Each step that this value needs, also in a lambda.
    public Stream<Step> steps() {
        return step.stream().flatMap(used -> concat(Stream.of(used), used.inner()));
    }

    // One rule of the plan with its values. The body is the content of its lambda.
    @Value
    public static class Step {
        Rule rule;
        List<Expr> operands;
        Optional<Body> body;

        @VisibleForTesting
        Stream<Step> inner() {
            return concat(operands.stream(), body.stream().map(Body::getResult))
                    .flatMap(Expr::steps)
                    .collect(Collectors.toUnmodifiableList())
                    .stream();
        }
    }

    @Value
    public static class Body {
        Expr variable;
        Expr result;
    }
}
