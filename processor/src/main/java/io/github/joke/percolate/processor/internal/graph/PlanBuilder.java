package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.NoArgsConstructor;
import lombok.Value;
import lombok.With;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.spi.Weights.NOOP;
import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.EACH;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.INPUT;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.NAMED;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.PRESENT;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;

// Puts the values of one method into its cheapest derivation. A goal knows only the type of its source; here it gets
// the
// value.
@NoArgsConstructor(onConstructor_ = @Inject)
public class PlanBuilder {

    // The value that the method returns. Call it only if the goal of the method is reached.
    public Expr build(final MethodPlan plan) {
        final var values = new LinkedHashMap<String, Expr>();
        plan.getInputs()
                .getAll()
                .forEach(input -> values.put(
                        input.getParameter(), new Expr(input.getType(), input.getParameter(), Optional.empty())));
        final var source = plan.getBinding().directPath().stream()
                .findFirst()
                .or(() -> plan.getInputs().implicit().map(Input::getParameter))
                .map(values::get)
                .orElse(null);
        return build(plan.getRoot(), new Scope(source, "", values, new IdentityHashMap<>()));
    }

    @VisibleForTesting
    Expr build(final GoalNode goal, final Scope scope) {
        final var winner = requireNonNull(goal.getWinner());
        final var path = goal.getGoal().getPath();
        if (!path.isEmpty()) {
            final var read = read(winner, path.get(0), scope);
            return build(winner.getOperands().get(1).getGoal().orElseThrow(), scope.withSource(read));
        }
        return winner.getOperands().size() > winner.getRule().getPremises().size()
                ? continued(goal, winner, scope)
                : step(goal, winner, scope, goal.getGoal().target());
    }

    // A call of a named method whose result is converted: the call gives the source of the rest.
    @VisibleForTesting
    Expr continued(final GoalNode goal, final RuleNode rule, final Scope scope) {
        final var rest = rule.getOperands().get(rule.getRule().getPremises().size());
        final var called = step(goal, rule, scope, rest.getPremise().getType());
        return build(rest.getGoal().orElseThrow(), scope.withSource(called));
    }

    @VisibleForTesting
    Expr step(final GoalNode goal, final RuleNode rule, final Scope scope, final TypeUse type) {
        final var operands = rule.getOperands().stream()
                .limit(rule.getRule().getPremises().size())
                .filter(operand -> !operand.getPremise().isScoped())
                .map(operand -> operand(goal, operand, scope))
                .collect(toUnmodifiableList());
        final var bodies = rule.getOperands().stream()
                .filter(operand -> operand.getPremise().isScoped())
                .map(operand -> body(goal, operand, scope))
                .collect(toUnmodifiableList());
        final var made = new Expr.Step(rule.getRule(), operands, bodies, Optional.of(rule.getStrategy()));
        return new Expr(type, scope.getName(), Optional.of(made));
    }

    // One read of a member of one value, for all targets that need it.
    @VisibleForTesting
    Expr read(final RuleNode accessor, final String segment, final Scope scope) {
        final var parent = requireNonNull(scope.getSource());
        return scope.getReads()
                .computeIfAbsent(parent, key -> new HashMap<>())
                .computeIfAbsent(
                        segment + ":" + accessor.getRule().getLabel(),
                        key -> accessed(accessor.getAccesses(), segment, parent));
    }

    // Each step reads from the value of the step before it.
    @VisibleForTesting
    Expr accessed(final List<Access> accesses, final String name, final Expr parent) {
        var value = parent;
        for (final var access : accesses) {
            value = accessed(access, name, value);
        }
        return value;
    }

    // A guarded read is the body of its guard, which reads from the variable of the body.
    @VisibleForTesting
    Expr accessed(final Access access, final String name, final Expr from) {
        final var guard = access.getGuard();
        if (guard.isEmpty()) {
            return read(access, name, from);
        }
        final var rule = guard.orElseThrow();
        final var variable =
                new Expr(rule.getPremises().get(1).getVariable().orElseThrow(), "element", Optional.empty());
        final var body = new Expr.Body(Optional.of(variable), read(access, name, variable));
        return new Expr(access.getResult(), name, Optional.of(new Expr.Step(rule, List.of(from), List.of(body))));
    }

    @VisibleForTesting
    Expr read(final Access access, final String name, final Expr from) {
        return new Expr(
                access.getResult(), name, Optional.of(new Expr.Step(access.getRead(), List.of(from), List.of())));
    }

    @VisibleForTesting
    Expr operand(final GoalNode goal, final Operand operand, final Scope scope) {
        final var needed = operand.getGoal();
        if (needed.isEmpty()) {
            return given(goal, operand.getPremise(), scope);
        }
        return build(needed.get(), within(goal, operand.getPremise(), scope));
    }

    // The scope in which the goal of a premise is built.
    @VisibleForTesting
    Scope within(final GoalNode goal, final Premise premise, final Scope scope) {
        switch (premise.getKind()) {
            case TEXT:
                return scope.withSource(literal(premise));
            case INPUT:
                return scope.withSource(parameter(goal, premise, scope));
            case MEMBER:
                return member(goal, premise.getName(), scope);
            default:
                return scope;
        }
    }

    // The text that the author wrote, as a value that the text goal converts.
    @VisibleForTesting
    Expr literal(final Premise premise) {
        final var text = premise.getKey();
        final var rule = Rule.of(Rule.Kind.USE, "text", NOOP, code -> CodeBlock.of("$S", text), List.of());
        return new Expr(
                premise.getVariable().orElseThrow(), "text", Optional.of(new Expr.Step(rule, List.of(), List.of())));
    }

    // The value of a premise that needs no goal: an ambient input, or the source itself.
    @VisibleForTesting
    Expr given(final GoalNode goal, final Premise premise, final Scope scope) {
        if (premise.getKind() == INPUT) {
            return parameter(goal, premise, scope);
        }
        return premise.getKind() == NAMED
                ? scope.input(goal.getGoal()
                        .getInputs()
                        .named(premise.getKey())
                        .orElseThrow()
                        .getParameter())
                : requireNonNull(scope.getSource());
    }

    // The parameter of the mapper method that a premise asks for by its name.
    @VisibleForTesting
    Expr parameter(final GoalNode goal, final Premise premise, final Scope scope) {
        return scope.input(goal.getGoal()
                .getInputs()
                .published(premise.getName())
                .orElseThrow()
                .getParameter());
    }

    // The scope of a member: it has its own source, and its values have its name.
    @VisibleForTesting
    Scope member(final GoalNode goal, final String member, final Scope scope) {
        final var source = goal.getGoal().getBinding().member(member).orElseThrow().directPath().stream()
                .findFirst()
                .map(scope::input)
                .orElse(null);
        final var name = ARGUMENT.equals(member) ? scope.getName() : member;
        return scope.withSource(source).withName(name);
    }

    // The content of a lambda or of a branch. Each body reads the source for itself, so a value that only one branch
    // needs is read only there.
    @VisibleForTesting
    Expr.Body body(final GoalNode goal, final Operand operand, final Scope scope) {
        final var premise = operand.getPremise();
        final var variable = premise.getVariable().map(type -> new Expr(type, "element", Optional.empty()));
        final var inner = variable.map(value -> withVariable(goal, premise.getKind(), value, scope))
                .orElseGet(() -> scope.withReads(new IdentityHashMap<>()));
        return new Expr.Body(variable, build(operand.getGoal().orElseThrow(), inner));
    }

    // The variable is the source of its body. The content of an absent source also stands for the parameter.
    @VisibleForTesting
    Scope withVariable(final GoalNode goal, final Premise.Kind kind, final Expr variable, final Scope scope) {
        final var inputs = new LinkedHashMap<>(scope.getInputs());
        if (kind == PRESENT) {
            goal.getGoal().getInputs().implicit().ifPresent(input -> inputs.put(input.getParameter(), variable));
        }
        final var name = kind == EACH ? "" : scope.getName();
        return new Scope(variable, name, inputs, new IdentityHashMap<>());
    }

    // The values that are visible at one place of the method.
    @Value
    @With
    static class Scope {
        @Nullable
        Expr source;

        String name;
        Map<String, Expr> inputs;
        Map<Expr, Map<String, Expr>> reads;

        @VisibleForTesting
        Expr input(final String parameter) {
            return requireNonNull(inputs.get(parameter), parameter);
        }
    }
}
