package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.conversion.Place;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// Why a step whose result does not fit the target is not used, for example a method with a @Nullable result. It states
// only why this step is not used, because a different reason can also exist. It does not name the type of the goal:
// that
// type can belong to an intermediate value that the author did not write.
//
// If no premise reads the source itself, a conversion of the source can also be missing. The refusal is then only a
// fallback.
@RequiredArgsConstructor
class ResultCheck {

    private final ResolveCtx ctx;

    @VisibleForTesting
    Optional<Refusal> refusalOf(final GoalKey goal, final Rule rule) {
        final var target = goal.target();
        return rule.getResult()
                .filter(result -> !ctx.isAssignable(result, target))
                .map(result -> Refusal.at(place -> Optional.of("'" + rule.getLabel() + reason(place, result, target)))
                        .correcting(place -> correction(place, result, target))
                        .asFallback(!readsSource(goal, rule)));
    }

    @VisibleForTesting
    boolean readsSource(final GoalKey goal, final Rule rule) {
        return rule.getPremises().stream()
                .filter(premise -> premise.getKind() != Premise.Kind.NAMED)
                .anyMatch(premise -> passes(goal, premise.getType()));
    }

    @VisibleForTesting
    boolean passes(final GoalKey goal, final TypeUse type) {
        return goal.source().filter(source -> ctx.fits(source, type)).isPresent();
    }

    @VisibleForTesting
    String reason(final Place place, final TypeUse result, final TypeUse target) {
        return isDifferentType(result, target) ? differentType(place, result, target) : nullableResult(place);
    }

    @VisibleForTesting
    String correction(final Place place, final TypeUse result, final TypeUse target) {
        return isDifferentType(result, target)
                ? "Declare the same nullness, or add a method that converts it"
                : nullableCorrection(place);
    }

    // Else the result is refused only because it can be null.
    @VisibleForTesting
    boolean isDifferentType(final TypeUse result, final TypeUse target) {
        return result.getNullness().fits(target.getNullness());
    }

    @VisibleForTesting
    String differentType(final Place place, final TypeUse result, final TypeUse target) {
        return "' cannot produce " + place.description() + ", because its result has the type " + result.text()
                + " and " + target.text() + " is necessary";
    }

    @VisibleForTesting
    String nullableResult(final Place place) {
        return place.isDeclared()
                ? "' cannot produce " + place.description() + ", because its result can be null and the target is not"
                        + " @Nullable"
                : "' is not used for " + place.description() + ", because its result can be null and the next"
                        + " conversion does not accept null";
    }

    @VisibleForTesting
    String nullableCorrection(final Place place) {
        return place.isDeclared()
                ? nullableTarget(place, "use a method whose result is not @Nullable")
                : "Use a method whose result is not @Nullable";
    }

    // The advice for a declared target that cannot take an absent value. A default belongs to a binding, so an element
    // has none. The other solution depends on where the value comes from.
    @VisibleForTesting
    String nullableTarget(final Place place, final String other) {
        return "Make the target @Nullable, "
                + (place.isElement() ? "" : "declare a defaultValue in @Map, ")
                + "or " + other;
    }
}
