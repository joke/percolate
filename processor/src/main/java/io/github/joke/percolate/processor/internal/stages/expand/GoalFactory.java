package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.GoalKey.Chain;
import io.github.joke.percolate.processor.internal.graph.Input;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Read;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Binding.NONE;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.NO_STEP;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.STEP;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.TEXT_STEP;
import static io.github.joke.percolate.spi.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.Premise.Kind.FROM;
import static io.github.joke.percolate.spi.Premise.Kind.BRANCH;
import static io.github.joke.percolate.spi.Premise.Kind.MEMBER;
import static io.github.joke.percolate.spi.Premise.Kind.OTHERWISE;
import static io.github.joke.percolate.spi.Premise.Kind.TEXT;
import static io.github.joke.percolate.spi.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static java.util.stream.Collectors.toUnmodifiableList;

// Creates the key of each goal: of the return value of a method, and of each premise of a rule. A key takes from its
// parent only what its own answer can depend on.
@RequiredArgsConstructor
class GoalFactory {

    private final ResolveCtx ctx;
    private final TypeDepth typeDepth;
    private final TypeShapes shapes;

    // The goal of the return value. The only mapped parameter is its source if no binding declares one.
    @VisibleForTesting
    GoalKey root(final ResolvedMethod method, final TypeUse target, final Binding binding, final MethodInputs inputs) {
        final var declared = declared(binding, target, inputs);
        final var implicit = binding.isBound() ? Optional.<Input>empty() : inputs.implicit();
        final var goal = implicit.map(input -> declared.toBuilder()
                        .source(Optional.of(input.getType()))
                        .build())
                .orElse(declared);
        return goal.toBuilder()
                .caller(Optional.of(method))
                .ceiling(signatureDepth(target, inputs))
                .build();
    }

    @VisibleForTesting
    int signatureDepth(final TypeUse target, final MethodInputs inputs) {
        return inputs.getAll().stream()
                .map(Input::getType)
                .mapToInt(typeDepth::declared)
                .reduce(typeDepth.declared(target), Math::max);
    }

    // The goal of a target as the author declared it, without the facts of its place.
    @VisibleForTesting
    GoalKey declared(final Binding binding, final TypeUse target, final MethodInputs inputs) {
        final var path = binding.directPath();
        final var source = path.stream().findFirst().flatMap(inputs::published).map(Input::getType);
        return GoalKey.builder()
                .source(source)
                .path(path.isEmpty() ? path : List.copyOf(path.subList(1, path.size())))
                .target(target)
                .binding(known(binding))
                .inputs(binding.isStructural() ? inputs : inputs.ambient())
                .chain(NO_STEP)
                .caller(Optional.empty())
                .ceiling(typeDepth.declared(target))
                .build();
    }

    // A binding without options, members, branches and a named method has no effect on the answer.
    @VisibleForTesting
    Binding known(final Binding binding) {
        return binding.isStructural()
                        || !binding.getOptions().isEmpty()
                        || binding.getUsing().isPresent()
                        || !binding.getBranches().isEmpty()
                ? binding
                : NONE;
    }

    // The same target from the source as a different type.
    @VisibleForTesting
    GoalKey to(final GoalKey goal, final TypeUse type) {
        return goal.toBuilder().target(type).chain(NO_STEP).build();
    }

    // The rest of the path, from the value of one segment.
    @VisibleForTesting
    GoalKey after(final GoalKey goal, final Read read) {
        final var path = goal.getPath();
        return raised(goal, read.getResult()).toBuilder()
                .source(Optional.of(read.getResult()))
                .path(path.subList(1, path.size()))
                .caller(Optional.empty())
                .chain(NO_STEP)
                .build();
    }

    // The same goal with a type that a declaration names, which its premises can use.
    @VisibleForTesting
    GoalKey raised(final GoalKey goal, final TypeUse declared) {
        return goal.toBuilder()
                .ceiling(Math.max(goal.getCeiling(), typeDepth.declared(declared)))
                .build();
    }

    @VisibleForTesting
    GoalKey member(final GoalKey goal, final Binding member, final TypeUse type) {
        return declared(member, type, goal.getInputs()).toBuilder()
                .caller(goal.getCaller())
                .ceiling(Math.max(goal.getCeiling(), typeDepth.declared(type)))
                .build();
    }

    // The value of the argument of a default is replaced by it when it is absent.
    @VisibleForTesting
    GoalKey fed(final GoalKey member, final String name) {
        return ARGUMENT.equals(name) ? member.toBuilder().defaulted(true).build() : member;
    }

    @VisibleForTesting
    GoalKey element(final GoalKey goal, final TypeUse item, final TypeUse type) {
        return goal.toBuilder()
                .source(Optional.of(item))
                .path(List.of())
                .target(type)
                .binding(NONE)
                .inputs(goal.getInputs().ambient())
                .chain(NO_STEP)
                .caller(Optional.empty())
                .defaulted(false)
                .returnedBy(Optional.empty())
                .build();
    }

    // The same target for the content of a source that can be absent.
    @VisibleForTesting
    GoalKey content(final GoalKey goal, final TypeUse content, final TypeUse type) {
        final var inputs = goal.getInputs();
        final var changed =
                inputs.implicit().map(input -> inputs.retyped(input, content)).orElse(inputs);
        return goal.toBuilder()
                .source(Optional.of(content))
                .path(List.of())
                .target(contentTarget(goal, type))
                .inputs(changed)
                .chain(NO_STEP)
                .build();
    }

    // The result of a named method can be null for a present value too, so the content is nullable if the target takes
    // that. Without a name, the content of equal types is mapped as equal types.
    @VisibleForTesting
    TypeUse contentTarget(final GoalKey goal, final TypeUse type) {
        return goal.using().isPresent() && shapes.takesNull(goal.target(), type) ? type.withNullness(NULLABLE) : type;
    }

    // Whether the source itself can be used as type.
    @VisibleForTesting
    boolean passes(final GoalKey goal, final TypeUse type) {
        return goal.source().filter(value -> ctx.fits(value, type)).isPresent();
    }

    // Whether Java accepts the source as type.
    @VisibleForTesting
    boolean accepts(final GoalKey goal, final TypeUse type) {
        return goal.source().filter(value -> ctx.isAssignable(value, type)).isPresent();
    }

    // Whether the premise takes the source as it is, so that it needs no goal. An argument of a call also takes what
    // Java converts there.
    @VisibleForTesting
    boolean isPassed(final GoalKey goal, final Rule rule, final Premise premise) {
        if (goal.isStructural()) {
            return false;
        }
        return rule.getKind() == CALL ? accepts(goal, premise.getType()) : passes(goal, premise.getType());
    }

    // The goal that reaches premise, or empty if the source or an ambient input is the value.
    @VisibleForTesting
    Optional<GoalKey> premiseGoal(final GoalKey goal, final Rule rule, final Premise premise) {
        final var parent = parent(goal, rule, premise);
        if (premise.getKind() == TEXT) {
            return Optional.of(text(parent, rule, premise));
        }
        return premise.isScoped() ? scopedGoal(parent, premise) : unscopedGoal(parent, rule, premise);
    }

    // The parameter types of a method are declared types.
    @VisibleForTesting
    GoalKey parent(final GoalKey goal, final Rule rule, final Premise premise) {
        return rule.getCall().isPresent() ? raised(goal, premise.getType()) : goal;
    }

    // The text that the author wrote is the source, with the options of the target that the rule did not use.
    @VisibleForTesting
    GoalKey text(final GoalKey goal, final Rule rule, final Premise premise) {
        final var options = goal.options().stream()
                .filter(option -> !rule.getConsumed().contains(option))
                .collect(toUnmodifiableList());
        return goal.toBuilder()
                .source(premise.getVariable())
                .path(List.of())
                .target(premise.getType())
                .binding(known(new Binding(options, Map.of(), List.of(), false, Set.of())))
                .inputs(goal.getInputs().ambient())
                .chain(NO_STEP)
                .build();
    }

    // The goal of a body of its own. Only the body for a value without a branch has no variable.
    @VisibleForTesting
    Optional<GoalKey> scopedGoal(final GoalKey goal, final Premise premise) {
        if (premise.getKind() == OTHERWISE) {
            return Optional.of(otherwise(goal));
        }
        return premise.getVariable().map(variable -> variableGoal(goal, premise, variable));
    }

    @VisibleForTesting
    GoalKey variableGoal(final GoalKey goal, final Premise premise, final TypeUse variable) {
        if (premise.getKind() == BRANCH) {
            return branch(goal, variable, premise.getType());
        }
        return premise.getKind() == Premise.Kind.EACH
                ? element(goal, variable, premise.getType())
                : content(goal, variable, premise.getType());
    }

    // The value of a branch is the complete source as its subtype, so it keeps the caller. It has no declarations.
    @VisibleForTesting
    GoalKey branch(final GoalKey goal, final TypeUse subtype, final TypeUse target) {
        final var declared = target.withNullness(goal.target().getNullness());
        return raised(raised(goal, subtype), declared).toBuilder()
                .source(Optional.of(subtype))
                .path(List.of())
                .target(declared)
                .binding(NONE)
                .inputs(goal.getInputs().ambient())
                .chain(NO_STEP)
                .defaulted(false)
                .returnedBy(Optional.empty())
                .build();
    }

    // The same goal without its branches.
    @VisibleForTesting
    GoalKey otherwise(final GoalKey goal) {
        return goal.toBuilder()
                .binding(known(goal.getBinding().withBranches(List.of())))
                .chain(NO_STEP)
                .build();
    }

    @VisibleForTesting
    Optional<GoalKey> unscopedGoal(final GoalKey goal, final Rule rule, final Premise premise) {
        if (premise.getKind() == MEMBER) {
            return goal.getBinding()
                    .member(premise.getName())
                    .map(member -> member(goal, member, premise.getType()))
                    .map(key -> fed(key, premise.getName()));
        }
        return premise.getKind() == FROM && !isPassed(goal, rule, premise)
                ? Optional.of(step(goal, rule, premise.getType()))
                : Optional.empty();
    }

    // The value that a call or a conversion needs is a step of a chain. The value of each other rule is not.
    @VisibleForTesting
    GoalKey step(final GoalKey goal, final Rule rule, final TypeUse type) {
        return isStep(rule)
                ? to(goal, type).toBuilder().chain(chainOf(goal, rule, type)).build()
                : to(goal, type);
    }

    @VisibleForTesting
    boolean isStep(final Rule rule) {
        return rule.getKind() == CALL || rule.getKind() == CONVERT;
    }

    // A text that a method reads, made from a value that is no text, is a step of its own.
    @VisibleForTesting
    Chain chainOf(final GoalKey goal, final Rule rule, final TypeUse type) {
        return isReadText(goal, rule, type) ? TEXT_STEP : STEP;
    }

    @VisibleForTesting
    boolean isReadText(final GoalKey goal, final Rule rule, final TypeUse type) {
        return rule.getKind() == CALL
                && isString(type)
                && goal.source().filter(this::isNoString).isPresent();
    }

    @VisibleForTesting
    boolean isString(final TypeUse type) {
        return ctx.isType(type.getType(), "java.lang.String");
    }

    @VisibleForTesting
    boolean isNoString(final TypeUse type) {
        return !isString(type);
    }
}
