package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.ParameterNames;
import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.graph.MethodInputs;
import io.github.joke.percolate.processor.internal.stages.Specificity;
import io.github.joke.percolate.processor.internal.stages.resolve.SourcePathCheck;
import io.github.joke.percolate.processor.internal.stages.resolve.Suggestions;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.ResolvedMethod;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Binding.NONE;
import static io.github.joke.percolate.processor.internal.graph.GoalKey.Chain.NO_STEP;
import static io.github.joke.percolate.spi.Rule.Kind.CALL;
import static java.util.stream.Collectors.toUnmodifiableList;

// The calls of a named method that the search selects, asked before the search. It asks the strategies as the search
// does and selects with NamedCase, so the engine knows which parameters take the source without reading an annotation.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class NamedCalls {

    private final List<ExpansionStrategy> strategies;
    private final SourcePathCheck sourcePaths;
    private final ParameterNames parameterNames;
    private final Specificity specificity;
    private final Suggestions suggestions;

    // The result types of the selected methods for this source, or none if no method takes a source.
    public List<TypeUse> results(
            final String name,
            final TypeUse source,
            final TypeUse target,
            final MethodInputs inputs,
            final ResolveCtx ctx) {
        final var offers =
                offers(goal(name, Optional.of(source), target, inputs), ctx).collect(toUnmodifiableList());
        final var named = namedCase(ctx);
        final var closest = named.preferred(named.closest(source, offers));
        return resultTypes(closest.isEmpty() ? named.preferred(offers) : closest);
    }

    // The same for a method that gets the parameters of the mapper method by name.
    public List<TypeUse> resultsByName(
            final String name, final TypeUse target, final MethodInputs inputs, final ResolveCtx ctx) {
        final var goal = goalByName(name, target, inputs);
        final var offers = offers(goal, ctx).collect(toUnmodifiableList());
        return resultTypes(namedCase(ctx).byName(goal, offers, this::ignore));
    }

    // Whether a method with the name takes a source. For a source, the strategies offer each such method.
    public boolean takesSource(
            final String name, final TypeUse target, final MethodInputs inputs, final ResolveCtx ctx) {
        return offers(goal(name, Optional.empty(), target, inputs), ctx)
                .findAny()
                .isPresent();
    }

    // Whether the parameters of the mapper method can give the arguments of a method with the name: a method has only
    // their names, no other method takes a different set of them, and none of these is the generated one.
    public boolean takesByName(
            final String name,
            final TypeUse target,
            final MethodInputs inputs,
            final ResolvedMethod generated,
            final ResolveCtx ctx) {
        final var goal = goalByName(name, target, inputs);
        final var arguments = arguments(new CallRules(ctx, parameterNames));
        final var candidates = arguments.candidates(goal, offers(goal, ctx).collect(toUnmodifiableList()));
        return !candidates.isEmpty()
                && !arguments.isMixed(candidates)
                && candidates.stream().noneMatch(offer -> isCallOf(offer, generated));
    }

    @VisibleForTesting
    boolean isCallOf(final Structure.Offer offer, final ResolvedMethod method) {
        return offer.getRule()
                .getCall()
                .filter(call -> call.getMethod().equals(method))
                .isPresent();
    }

    @VisibleForTesting
    List<TypeUse> resultTypes(final List<Structure.Offer> offers) {
        return offers.stream()
                .flatMap(offer -> offer.getRule().getResult().stream())
                .distinct()
                .collect(toUnmodifiableList());
    }

    // The goal of a target with this named method and this source.
    @VisibleForTesting
    GoalKey goal(final String name, final Optional<TypeUse> source, final TypeUse target, final MethodInputs inputs) {
        return bare(target, inputs)
                .source(source)
                .binding(NONE.withUsing(Optional.of(name)))
                .build();
    }

    @VisibleForTesting
    GoalKey goalByName(final String name, final TypeUse target, final MethodInputs inputs) {
        return bare(target, inputs)
                .source(Optional.empty())
                .binding(new Binding(List.of(), Map.of(), List.of(), true, Set.of()).withUsing(Optional.of(name)))
                .build();
    }

    @VisibleForTesting
    GoalKey.GoalKeyBuilder bare(final TypeUse target, final MethodInputs inputs) {
        return GoalKey.builder()
                .path(List.of())
                .target(target)
                .inputs(inputs)
                .chain(NO_STEP)
                .caller(Optional.empty());
    }

    // The calls that the strategies offer for the goal. Their refusals are of no interest here: the search has them
    // too.
    @VisibleForTesting
    Stream<Structure.Offer> offers(final GoalKey goal, final ResolveCtx ctx) {
        return strategies.stream().flatMap(strategy -> offers(strategy, goal, ctx));
    }

    @VisibleForTesting
    Stream<Structure.Offer> offers(final ExpansionStrategy strategy, final GoalKey goal, final ResolveCtx ctx) {
        final var rules = new ArrayList<Rule>();
        strategy.rules(goal, ctx).forEach(answer -> answer.match(rules::add, this::ignore, this::ignore));
        return rules.stream()
                .filter(rule -> rule.getKind() == CALL)
                .map(rule -> new Structure.Offer(strategy.getClass(), rule));
    }

    // A refusal or a decline of the offer.
    @VisibleForTesting
    void ignore(final Object refused) {}

    @VisibleForTesting
    NamedCase namedCase(final ResolveCtx ctx) {
        final var callRules = new CallRules(ctx, parameterNames);
        return new NamedCase(
                ctx, callRules, new Offers(), new TypeShapes(ctx), sourcePaths, specificity, arguments(callRules));
    }

    @VisibleForTesting
    Arguments arguments(final CallRules callRules) {
        return new Arguments(new ArgumentRefusals(callRules, parameterNames, suggestions));
    }
}
