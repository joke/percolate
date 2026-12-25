package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.NoArgsConstructor;
import lombok.Value;
import lombok.With;
import org.jspecify.annotations.Nullable;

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

    Expr build(final GoalNode goal, final Scope scope) {
        final var winner = Objects.requireNonNull(goal.getWinner());
        final var path = goal.getGoal().getPath();
        if (!path.isEmpty()) {
            final var read = read(winner, path.get(0), scope);
            return build(winner.getOperands().get(1).getGoal().orElseThrow(), scope.withSource(read));
        }
        final var operands = new ArrayList<Expr>();
        Optional<Expr.Body> body = Optional.empty();
        for (final var operand : winner.getOperands()) {
            if (operand.getPremise().isScoped()) {
                body = Optional.of(body(goal, operand, scope));
            } else {
                operands.add(operand(goal, operand, scope));
            }
        }
        return new Expr(
                goal.getGoal().getTarget(),
                scope.getName(),
                Optional.of(new Expr.Step(winner.getRule(), List.copyOf(operands), body)));
    }

    // One read of a member of one value, for all targets that need it.
    Expr read(final RuleNode accessor, final String segment, final Scope scope) {
        final var parent = Objects.requireNonNull(scope.getSource());
        return scope.getReads()
                .computeIfAbsent(parent, key -> new HashMap<>())
                .computeIfAbsent(
                        segment + ":" + accessor.getRule().getLabel(),
                        key -> new Expr(
                                accessor.getOperands().get(1).getPremise().getType(),
                                segment,
                                Optional.of(new Expr.Step(accessor.getRule(), List.of(parent), Optional.empty()))));
    }

    Expr operand(final GoalNode goal, final Operand operand, final Scope scope) {
        final var needed = operand.getGoal();
        if (needed.isEmpty()) {
            return given(goal, operand.getPremise(), scope);
        }
        return operand.getPremise().getKind() == Premise.Kind.MEMBER
                ? build(needed.get(), member(goal, operand.getPremise().getName(), scope))
                : build(needed.get(), scope);
    }

    // The value of a premise that needs no goal: an ambient input, or the source itself.
    Expr given(final GoalNode goal, final Premise premise, final Scope scope) {
        return premise.getKind() == Premise.Kind.NAMED
                ? scope.input(goal.getGoal()
                        .getInputs()
                        .named(premise.getKey())
                        .orElseThrow()
                        .getParameter())
                : Objects.requireNonNull(scope.getSource());
    }

    // The scope of a member: it has its own source, and its values have its name.
    Scope member(final GoalNode goal, final String member, final Scope scope) {
        final var source = goal.getGoal().getBinding().member(member).orElseThrow().directPath().stream()
                .findFirst()
                .map(scope::input)
                .orElse(null);
        final var name = Goal.ARGUMENT.equals(member) ? scope.getName() : member;
        return scope.withSource(source).withName(name);
    }

    // The content of a lambda: its variable is the source, and also the input that it stands for.
    Expr.Body body(final GoalNode goal, final Operand operand, final Scope scope) {
        final var variable = new Expr(operand.getPremise().getVariable().orElseThrow(), "element", Optional.empty());
        final var inputs = new LinkedHashMap<>(scope.getInputs());
        final var isContent = operand.getPremise().getKind() == Premise.Kind.PRESENT;
        if (isContent) {
            goal.getGoal().getInputs().implicit().ifPresent(input -> inputs.put(input.getParameter(), variable));
        }
        final var inner = new Scope(variable, isContent ? scope.getName() : "", inputs, new IdentityHashMap<>());
        return new Expr.Body(variable, build(operand.getGoal().orElseThrow(), inner));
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

        Expr input(final String parameter) {
            return Objects.requireNonNull(inputs.get(parameter), parameter);
        }
    }
}
