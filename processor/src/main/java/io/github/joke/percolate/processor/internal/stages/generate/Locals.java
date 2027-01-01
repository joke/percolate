package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.NameAllocator;
import io.github.joke.percolate.processor.internal.graph.Expr;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.code.Codegen.Form.STATEMENTS;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.TEXT;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.BRANCH;
import static java.lang.Character.toLowerCase;

// The variables of one method body. A value that a step makes gets a local variable if it is an argument of a step with
// more arguments than one, or if more steps than one use it. A value that comes from a text is a default and stays
// where it is used, so that it is only computed if it is used.
final class Locals {

    // The equality of Expr is identity.
    private final ConcurrentMap<Expr, Integer> uses = new ConcurrentHashMap<>();
    private final ConcurrentMap<Expr, CodeBlock> variables = new ConcurrentHashMap<>();
    // The allocator of the current rendering is the first one.
    private final Deque<NameAllocator> names = new ArrayDeque<>(List.of(new NameAllocator()));

    Locals(final Expr result, final Collection<String> parameters) {
        parameters.forEach(this::newName);
        count(result);
    }

    @VisibleForTesting
    void count(final Expr value) {
        value.getStep().ifPresent(this::countStep);
    }

    @VisibleForTesting
    void countStep(final Expr.Step step) {
        for (var index = 0; index < step.getOperands().size(); index++) {
            countOperand(step.getOperands().get(index), weight(step, index));
        }
        step.getBodies().forEach(body -> count(body.getResult()));
    }

    // The source of branches is read by the test of each branch and by its cast, so it gets a variable. Statements
    // with bodies can become a helper method, whose parameters are the variables that they read.
    @VisibleForTesting
    int weight(final Expr.Step step, final int index) {
        return isReadOften(step) || isShared(step, index) ? 2 : 1;
    }

    @VisibleForTesting
    boolean isReadOften(final Expr.Step step) {
        return step.getRule().getKind() == BRANCH || isSelection(step);
    }

    @VisibleForTesting
    boolean isSelection(final Expr.Step step) {
        return step.getRule().getCodegen().form() == STATEMENTS
                && !step.getBodies().isEmpty();
    }

    @VisibleForTesting
    boolean isShared(final Expr.Step step, final int index) {
        return step.getOperands().size() > 1 && step.valuePremises().get(index).getKind() != TEXT;
    }

    @VisibleForTesting
    void countOperand(final Expr operand, final int weight) {
        final var isFirst = !uses.containsKey(operand);
        uses.merge(operand, weight, Integer::sum);
        if (isFirst) {
            count(operand);
        }
    }

    @VisibleForTesting
    boolean isLocal(final Expr value) {
        return value.getStep().isPresent() && uses.getOrDefault(value, 0) > 1;
    }

    @VisibleForTesting
    String declare(final Expr value) {
        final var name = newName(value.getName().isEmpty() ? "value" : value.getName());
        variables.put(value, CodeBlock.of("$N", name));
        return name;
    }

    // The variable of a body that the generated code does not declare itself: the strategy says how it is read.
    @VisibleForTesting
    void bind(final Expr variable, final CodeBlock reference) {
        variables.put(variable, reference);
    }

    // What rendering gives. The variables that it declares are visible only inside of it, so a second rendering of
    // the same values declares its own ones.
    @VisibleForTesting
    <T> T isolated(final Supplier<T> rendering) {
        final var visible = Set.copyOf(variables.keySet());
        final var rendered = rendering.get();
        variables.keySet().retainAll(visible);
        return rendered;
    }

    // The names that are taken now.
    @VisibleForTesting
    NameAllocator snapshot() {
        return names.getFirst().clone();
    }

    // What rendering gives if it starts with the names of start. The names that are taken stay as they are. A second
    // rendering of a body starts with the names of the first one, so both give the same text and the same helpers.
    @VisibleForTesting
    <T> T replayed(final NameAllocator start, final Supplier<T> rendering) {
        names.addFirst(start.clone());
        final var rendered = rendering.get();
        names.removeFirst();
        return rendered;
    }

    // A name that no other variable of the method has.
    @VisibleForTesting
    String newName(final String hint) {
        return names.getFirst().newName(hint);
    }

    // The variable of a lambda, named after its type.
    @VisibleForTesting
    String declareElement(final Expr variable) {
        final var name = lambdaName(variable.getType().getType());
        variables.put(variable, CodeBlock.of("$N", name));
        return name;
    }

    @VisibleForTesting
    String lambdaName(final TypeMirror type) {
        final var simple = type instanceof DeclaredType
                ? ((DeclaredType) type).asElement().getSimpleName().toString()
                : "";
        return newName(simple.isEmpty() ? "element" : toLowerCase(simple.charAt(0)) + simple.substring(1));
    }

    @VisibleForTesting
    boolean isDeclared(final Expr value) {
        return variables.containsKey(value);
    }

    // A local variable, the variable of a lambda, or a parameter.
    @VisibleForTesting
    CodeBlock reference(final Expr value) {
        return variables.getOrDefault(value, CodeBlock.of("$N", value.getName()));
    }
}
