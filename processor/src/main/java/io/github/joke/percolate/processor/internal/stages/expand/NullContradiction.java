package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.container.ContainerView;
import io.github.joke.percolate.spi.conversion.Place;
import io.github.joke.percolate.spi.conversion.Refusal;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Rule.Kind.BUILD;

// Why the source does not feed the declared target: it can be absent, or a type argument has a different nullness
// (design D4 of change move-shared-decisions-into-engine). Percolate never generates a check that throws, so the author
// must decide (design D9 of change make-nullness-explicit).
@RequiredArgsConstructor
class NullContradiction {

    private final ResolveCtx ctx;
    private final ResultCheck resultCheck;

    // The explanation for a goal that no strategy refused, with the rules that the strategies offer. A rule that makes
    // the target and uses an option of the goal handles the absent value as the author declared it.
    @VisibleForTesting
    Optional<Refusal> refusalOf(final GoalKey goal, final List<Rule> offered) {
        return goal.source()
                .filter(source -> !usesOption(goal, offered))
                .flatMap(source -> absence(goal.target(), source).or(() -> differentParts(source, goal.target())));
    }

    @VisibleForTesting
    boolean usesOption(final GoalKey goal, final List<Rule> offered) {
        final var options = goal.options();
        return offered.stream().filter(rule -> rule.getKind() == BUILD).anyMatch(rule -> rule.getConsumed().stream()
                .anyMatch(options::contains));
    }

    // Only a target that the author declared states the contradiction.
    @VisibleForTesting
    Refusal declared(final Function<Place, String> text, final Function<Place, String> advice) {
        return Refusal.at(place -> place.isDeclared() ? Optional.of(text.apply(place)) : Optional.empty())
                .correcting(advice);
    }

    @VisibleForTesting
    Optional<Refusal> absence(final TypeUse target, final TypeUse source) {
        if (acceptsAbsence(target) || !source.canBeAbsent(ctx)) {
            return Optional.empty();
        }
        final var method = "add a method such as '" + target.text() + " convert(" + source.text() + " source)'";
        return Optional.of(declared(
                place -> message(place.description(), source.isNullable()),
                place -> resultCheck.nullableTarget(place, method)));
    }

    // An empty sequence does not stand for an absent value.
    @VisibleForTesting
    boolean acceptsAbsence(final TypeUse target) {
        return target.isNullable()
                || ctx.containerOf(target).filter(ContainerView::isPresence).isPresent();
    }

    // A raw type has no arguments, so there is nothing to compare.
    @VisibleForTesting
    boolean hasNoParts(final TypeUse source, final TypeUse demanded) {
        return source.getArguments().isEmpty() || demanded.getArguments().isEmpty();
    }

    // The types are equal for Java, and only the nullness of a type argument is different. It is reported if no
    // element mapping and no method solves the difference.
    @VisibleForTesting
    Optional<Refusal> differentParts(final TypeUse source, final TypeUse demanded) {
        if (hasNoParts(source, demanded)
                || !ctx.isAssignableType(source, demanded)
                || ctx.fits(source.withNullness(demanded.getNullness()), demanded)) {
            return Optional.empty();
        }
        return Optional.of(declared(
                place -> "the source of " + place.description() + " has the type " + source.text()
                        + ", but the target has the type " + demanded.text(),
                place -> "Declare the same nullness, or add a method that converts it"));
    }

    @VisibleForTesting
    String message(final String target, final boolean isNullable) {
        return "the source of " + target + " can be " + (isNullable ? "null" : "empty") + ", but the target is not"
                + " @Nullable";
    }
}
