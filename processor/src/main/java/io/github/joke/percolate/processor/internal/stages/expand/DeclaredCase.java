package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.GoalKey;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Rule.Kind.BUILD;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CALL;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.PRESENT;
import static io.github.joke.percolate.spi.conversion.Rule.Kind.WRAP;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// The goals that the declaration decides: declared members build the target (case 0), and a target without a source is
// a constant or a value that is made from nothing.
@RequiredArgsConstructor
class DeclaredCase {

    private final TypeShapes shapes;
    private final Offers offers;

    // The members can be built inside of a container, or be absent with the source.
    @VisibleForTesting
    List<Structure.Offer> declared(final GoalKey goal, final List<Structure.Offer> all) {
        return goal.getBinding().isBuilt() ? withMembers(goal, all) : offers.of(all, BUILD);
    }

    @VisibleForTesting
    List<Structure.Offer> withMembers(final GoalKey goal, final List<Structure.Offer> all) {
        final var isWrapped = isWrapped(goal);
        return isLifted(goal, isWrapped) ? absent(isWrapped, all) : offers.of(all, isWrapped ? WRAP : BUILD);
    }

    // One value into a container. A sequence for a sequence is mapped element by element.
    @VisibleForTesting
    boolean isWrapped(final GoalKey goal) {
        return shapes.isContainer(goal.target())
                && goal.source().filter(shapes::isSequence).isEmpty();
    }

    // The source can be absent, and the target takes this.
    @VisibleForTesting
    boolean isLifted(final GoalKey goal, final boolean isWrapped) {
        return goal.source().filter(shapes::canBeAbsent).isPresent()
                && (isWrapped || goal.target().isNullable());
    }

    // The members are built from the present value. A container that does not take an absent value wraps it.
    @VisibleForTesting
    List<Structure.Offer> absent(final boolean isWrapped, final List<Structure.Offer> all) {
        final var present = offers.of(all, PRESENT);
        return present.isEmpty() && isWrapped ? offers.of(all, WRAP) : present;
    }

    @VisibleForTesting
    List<Structure.Offer> constant(final GoalKey goal, final List<Structure.Offer> all) {
        final var made = concat(offers.of(all, CONVERT).stream(), offers.of(all, CALL).stream());
        final var others = offers.of(all, shapes.isContainer(goal.target()) ? WRAP : BUILD);
        return concat(made, others.stream()).collect(toUnmodifiableList());
    }
}
