package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.function.Predicate.not;
import static java.util.stream.Stream.concat;

// One value of the generated code: the result of a step, a parameter, or the variable of a body. Equality is
// identity: a value that two steps use is one local variable.
@Getter
@RequiredArgsConstructor
public final class Expr {

    private final TypeUse type;

    // The name of the target or of the source segment, for a local variable or a parameter.
    private final String name;

    private final Optional<Step> step;

    // This value and each value that it needs, also in a body.
    public Stream<Expr> values() {
        return concat(Stream.of(this), step.stream().flatMap(used -> concat(
                        used.getOperands().stream(),
                        used.getBodies().stream()
                                .flatMap(body -> concat(body.getVariable().stream(), Stream.of(body.getResult()))))
                .flatMap(Expr::values)));
    }

    // Each step that this value needs, also in a body.
    public Stream<Step> steps() {
        return step.stream().flatMap(used -> concat(Stream.of(used), used.inner()));
    }

    // One rule of the plan with its values. A body is the content of a lambda or of a branch, one for each premise
    // that has a body of its own, in the order of the premises.
    @Value
    @AllArgsConstructor
    public static class Step {
        Rule rule;
        List<Expr> operands;
        List<Body> bodies;

        // The extension that gave the rule. A step that the engine makes for a read of a path has none.
        Optional<Class<? extends Extension>> extension;

        public Step(final Rule rule, final List<Expr> operands, final List<Body> bodies) {
            this(rule, operands, bodies, Optional.empty());
        }

        // The error of code that does not fit its step. A stack trace does not have a frame of the extension in each
        // case, for example if the code is a method reference of the SPI, so the error names it itself.
        public IllegalStateException defect(final String text) {
            return extension
                    .map(origin -> new IllegalStateException(text, new StepOrigin(origin)))
                    .orElseGet(() -> new IllegalStateException(text));
        }

        // The premises that have a value, in the order of the operands.
        public List<Premise> valuePremises() {
            return rule.getPremises().stream().filter(not(Premise::isScoped)).collect(Collectors.toUnmodifiableList());
        }

        // The premises that have a body, in the order of the bodies.
        public List<Premise> bodyPremises() {
            return rule.getPremises().stream().filter(Premise::isScoped).collect(Collectors.toUnmodifiableList());
        }

        @VisibleForTesting
        Stream<Step> inner() {
            return concat(operands.stream(), bodies.stream().map(Body::getResult))
                    .flatMap(Expr::steps)
                    .collect(Collectors.toUnmodifiableList())
                    .stream();
        }
    }

    @Value
    public static class Body {
        // The body of a value without a branch has none: it reads the source itself.
        Optional<Expr> variable;
        Expr result;
    }
}
