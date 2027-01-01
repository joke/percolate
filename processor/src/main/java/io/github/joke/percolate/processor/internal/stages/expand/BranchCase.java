package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Binding;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Refusal;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.BRANCH;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.PRESENT;
import static java.util.stream.Collectors.toUnmodifiableList;

// The goal with declared branches for the subtypes of its source. The rules for an absent source come first, because
// null has no subtype. A present source is decided by the branches alone.
@RequiredArgsConstructor
class BranchCase {

    private final TypeShapes shapes;
    private final Offers offers;

    @VisibleForTesting
    List<Structure.Offer> select(final GoalKey goal, final List<Structure.Offer> all, final Consumer<Refusal> refuse) {
        if (isValue(goal.getBinding())) {
            refuse(
                    refuse,
                    "a defaultValue or constant for the return value cannot be used with @MapSubtype",
                    "Remove it, or name a method for the values without a branch with @Map(source = \"...\", using ="
                            + " \"...\")");
            return List.of();
        }
        final var source = goal.source();
        if (source.isEmpty()) {
            refuse(
                    refuse,
                    "the branches need one source",
                    "Declare it for the return value, for example with @Map(source = ...)");
            return List.of();
        }
        return shapes.canBeAbsent(source.orElseThrow()) ? offers.of(all, PRESENT) : dispatch(goal, all, refuse);
    }

    // A default is a member of the return value, and a constant is a binding without a source path. A goal with one of
    // them has no source of its own.
    @VisibleForTesting
    boolean isValue(final Binding binding) {
        return binding.member(ARGUMENT).isPresent()
                || (binding.isBound()
                        && binding.getSourcePath().isEmpty()
                        && binding.getUsing().isEmpty());
    }

    // A declaration for other values has an effect only if a rule needs it.
    @VisibleForTesting
    List<Structure.Offer> dispatch(
            final GoalKey goal, final List<Structure.Offer> all, final Consumer<Refusal> refuse) {
        final var rules = offers.of(all, BRANCH);
        final var declared = declaration(goal);
        if (declared.isEmpty()) {
            return rules;
        }
        final var reaching = rules.stream().filter(this::reachesOtherwise).collect(toUnmodifiableList());
        if (reaching.size() < rules.size()) {
            refuse(
                    refuse,
                    "no value reaches " + declared.orElseThrow()
                            + ", because the branches cover each value of the source",
                    "Remove it");
        }
        return reaching;
    }

    // What the author declared for other values only. A source also says which value the branches read.
    @VisibleForTesting
    Optional<String> declaration(final GoalKey goal) {
        return goal.using().map(name -> "using = \"" + name + "\"").or(() -> Optional.of(
                        "the declared parts of the target")
                .filter(parts -> goal.getBinding().isBuilt()));
    }

    @VisibleForTesting
    boolean reachesOtherwise(final Structure.Offer offer) {
        return offer.getRule().getPremises().stream().anyMatch(premise -> premise.getKind() == Premise.Kind.OTHERWISE);
    }

    @VisibleForTesting
    void refuse(final Consumer<Refusal> refuse, final String text, final String correction) {
        refuse.accept(Refusal.at(place -> Optional.of(text)).correcting(correction));
    }
}
