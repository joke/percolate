package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.processor.internal.stages.Specificity;
import io.github.joke.percolate.processor.internal.stages.resolve.SourcePathCheck;
import io.github.joke.percolate.processor.model.Origin;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.Rule.Kind.PRESENT;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;

// The goal whose method the author named with using. With a source, the types select between the methods of that name
// as they select
// between own methods, and cost never does. If none takes the source directly, each one is offered, and only one of
// them can have a plan.
@RequiredArgsConstructor
class NamedCase {

    // The number of methods that is a selection.
    private static final int ONE = 1;

    private final ResolveCtx ctx;
    private final CallRules callRules;
    private final Offers offers;
    private final TypeShapes shapes;
    private final SourcePathCheck sourcePaths;
    private final Specificity specificity;
    private final Arguments arguments;

    @VisibleForTesting
    List<Structure.Offer> select(final GoalKey goal, final List<Structure.Offer> all, final Consumer<Refusal> refuse) {
        final var calls = offers.of(all, CALL);
        if (goal.hasNamedArguments()) {
            return byName(goal, calls, refuse);
        }
        final var closest = sourceOf(goal).map(source -> closest(source, calls)).orElseGet(List::of);
        final var best = preferred(closest);
        if (best.size() > ONE) {
            refuse(refuse, ambiguity(goal, best), "Give the methods different names");
            return List.of();
        }
        final var candidates = best.isEmpty() ? preferred(calls) : best;
        return goal.source()
                .filter(shapes::canBeAbsent)
                .map(source -> absent(goal, candidates, all, refuse))
                .orElseGet(() -> callable(goal, candidates, refuse));
    }

    // Without a source, the names say which methods are candidates, and the types select between them. A method that
    // lacks a name is offered only if each one does, so that the search says why.
    @VisibleForTesting
    List<Structure.Offer> byName(
            final GoalKey goal, final List<Structure.Offer> calls, final Consumer<Refusal> refuse) {
        final var candidates = arguments.candidates(goal, calls);
        if (candidates.isEmpty()) {
            return calls;
        }
        return arguments.isMixed(candidates)
                ? rejected(refuse, differing(goal, candidates))
                : selected(goal, candidates, refuse);
    }

    // The closest candidate, else each one, so that the search finds the one with a conversion.
    @VisibleForTesting
    List<Structure.Offer> selected(
            final GoalKey goal, final List<Structure.Offer> candidates, final Consumer<Refusal> refuse) {
        final var best = preferred(closestByName(goal, candidates));
        if (best.size() > ONE) {
            return rejected(refuse, ambiguity(goal, best));
        }
        return callable(goal, best.isEmpty() ? preferred(candidates) : best, refuse);
    }

    @VisibleForTesting
    List<Structure.Offer> rejected(final Consumer<Refusal> refuse, final String text) {
        refuse(refuse, text, "Give the methods different names");
        return List.of();
    }

    // The most specific methods that take the arguments without a conversion, first without boxing; none if no method
    // does.
    @VisibleForTesting
    List<Structure.Offer> closestByName(final GoalKey goal, final List<Structure.Offer> candidates) {
        return Stream.<BiPredicate<TypeUse, TypeUse>>of(this::isSubtype, ctx::isAssignable)
                .map(takes -> candidates.stream()
                        .filter(offer -> arguments.takes(goal, offer, takes))
                        .collect(toUnmodifiableList()))
                .filter(found -> !found.isEmpty())
                .findFirst()
                .map(found -> specificity.mostSpecific(found, this::signature, ctx))
                .orElseGet(List::of);
    }

    // The source of the binding. With a default, the source stands below the target.
    @VisibleForTesting
    Optional<TypeUse> sourceOf(final GoalKey goal) {
        return goal.source().or(() -> goal.getBinding()
                .member(ARGUMENT)
                .map(Binding::getSourcePath)
                .flatMap(path ->
                        sourcePaths.types(path, goal.getInputs(), ctx).stream().findFirst()));
    }

    // The most specific methods that take the source without a conversion, or else its present value; none if no method
    // does.
    @VisibleForTesting
    List<Structure.Offer> closest(final TypeUse source, final List<Structure.Offer> calls) {
        final var value = value(source);
        return Stream.<Supplier<List<Structure.Offer>>>of(
                        () -> matching(calls, source::equals),
                        () -> matching(calls, parameter -> isSubtype(source, parameter)),
                        () -> matching(calls, parameter -> ctx.isAssignable(source, parameter)),
                        () -> matching(calls, parameter -> isSubtype(value, parameter)),
                        () -> matching(calls, parameter -> ctx.isAssignable(value, parameter)))
                .map(Supplier::get)
                .filter(found -> !found.isEmpty())
                .findFirst()
                .map(found -> specificity.mostSpecific(found, this::signature, ctx))
                .orElseGet(List::of);
    }

    // Whether Java takes the value without boxing or unboxing. A primitive value is also a subtype of a wider one.
    @VisibleForTesting
    boolean isSubtype(final TypeUse value, final TypeUse parameter) {
        return ctx.fits(value, parameter) || isWidened(value.getType(), parameter.getType());
    }

    @VisibleForTesting
    boolean isWidened(final TypeMirror value, final TypeMirror parameter) {
        return ctx.isPrimitive(value)
                && ctx.isPrimitive(parameter)
                && ctx.types().isSubtype(value, parameter);
    }

    // The value of a source that is present.
    @VisibleForTesting
    TypeUse value(final TypeUse source) {
        final var plain = source.withNullness(NON_NULL);
        return ctx.containerOf(plain)
                .filter(ContainerView::isPresence)
                .map(view -> view.element().withNullness(NON_NULL))
                .orElse(plain);
    }

    @VisibleForTesting
    List<Structure.Offer> matching(final List<Structure.Offer> calls, final Predicate<TypeUse> takes) {
        return calls.stream().filter(offer -> takes.test(parameter(offer))).collect(toUnmodifiableList());
    }

    // Of the methods with one parameter type, the one of the mapper itself, else the one of the first used type.
    @VisibleForTesting
    List<Structure.Offer> preferred(final List<Structure.Offer> found) {
        return found.stream()
                .filter(offer -> found.stream().noneMatch(rival -> precedes(rival, offer)))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean precedes(final Structure.Offer first, final Structure.Offer second) {
        return Origin.of(call(first)).position() < Origin.of(call(second)).position()
                && specificity.isSame(signature(first), signature(second), ctx);
    }

    @VisibleForTesting
    MethodCandidate call(final Structure.Offer offer) {
        return offer.getRule().getCall().orElseThrow();
    }

    @VisibleForTesting
    TypeUse parameter(final Structure.Offer offer) {
        return callRules.argument(offer.getRule()).orElseThrow();
    }

    // The parameter types by their names. With a source there is one, so that its name does not matter.
    @VisibleForTesting
    Map<String, TypeMirror> signature(final Structure.Offer offer) {
        final var named = arguments.signature(offer);
        return named.isEmpty() ? Map.of("", parameter(offer).getType()) : named;
    }

    // A source that can be absent goes to the methods that accept this. If none does, the present value is mapped.
    @VisibleForTesting
    List<Structure.Offer> absent(
            final GoalKey goal,
            final List<Structure.Offer> candidates,
            final List<Structure.Offer> all,
            final Consumer<Refusal> refuse) {
        final var source = goal.source().orElseThrow();
        final var accepting = candidates.stream()
                .filter(offer -> acceptsAbsent(source, parameter(offer)))
                .collect(toUnmodifiableList());
        return accepting.isEmpty() ? offers.of(all, PRESENT) : callable(goal, accepting, refuse);
    }

    // A method takes an absent source if its parameter can be absent, and the source reaches it as such a value. A
    // source that can only be read by blocking, such as a Mono, reaches only a parameter that takes it as it is.
    @VisibleForTesting
    boolean acceptsAbsent(final TypeUse source, final TypeUse parameter) {
        return shapes.canBeAbsent(parameter)
                && (ctx.isAssignableType(source.getType(), parameter.getType()) || shapes.isReadable(source));
    }

    // A method that would call itself with its complete source never ends. Each other cycle is found after the search.
    @VisibleForTesting
    List<Structure.Offer> callable(
            final GoalKey goal, final List<Structure.Offer> candidates, final Consumer<Refusal> refuse) {
        candidates.stream()
                .filter(offer -> isItself(goal, offer))
                .forEach(offer -> refuse(
                        refuse, endless(call(offer)), "Give it a part of the source, or name a different method"));
        return candidates.stream().filter(offer -> !isItself(goal, offer)).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isItself(final GoalKey goal, final Structure.Offer offer) {
        return goal.getCaller().filter(call(offer).getMethod()::equals).isPresent();
    }

    @VisibleForTesting
    String endless(final MethodCandidate call) {
        return "using = \"" + call.getMethod().getMethod().getSimpleName()
                + "\" calls the method itself with its complete source, so the call never ends";
    }

    @VisibleForTesting
    String ambiguity(final GoalKey goal, final List<Structure.Offer> found) {
        return names(goal, found) + ", and neither is more specific";
    }

    @VisibleForTesting
    String differing(final GoalKey goal, final List<Structure.Offer> found) {
        return names(goal, found) + ", which take different parameters";
    }

    @VisibleForTesting
    String names(final GoalKey goal, final List<Structure.Offer> found) {
        final var methods = found.stream()
                .map(offer -> "'" + Signatures.of(call(offer).getMethod()) + "'")
                .sorted()
                .collect(joining(" and "));
        return "ambiguous method: using = \"" + goal.using().orElseThrow() + "\" names " + methods;
    }

    @VisibleForTesting
    void refuse(final Consumer<Refusal> refuse, final String text, final String correction) {
        refuse.accept(Refusal.at(place -> Optional.of(text)).correcting(correction));
    }
}
