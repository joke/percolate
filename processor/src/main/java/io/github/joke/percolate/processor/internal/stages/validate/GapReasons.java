package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.spi.conversion.Refusal;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toMap;

// The refusals that explain a gap, by their text. The nearest ones with a reason win. A reason that is only a fallback
// counts only if there is no other one.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class GapReasons {

    private final UnreachedGoals unreachedGoals;

    @VisibleForTesting
    Map<String, Reason> of(final GapChain.Link top, final GapChain.Link miss) {
        final var levels = unreachedGoals.levels(top.getGoal(), top.getSpot());
        return nearest(levels.stream().map(level -> causes(top.getGoal(), level, miss)), not(Refusal::isFallback))
                .or(() -> nearest(
                        levels.stream().map(level -> level.entrySet().stream()
                                .filter(entry -> isAt(entry.getValue(), miss.getSpot()))),
                        Refusal::isFallback))
                .orElseGet(Map::of);
    }

    // A target with declared parts is built from them. If a part is what misses, a reason about the own source of the
    // target is not the cause, and its solutions do not help.
    @VisibleForTesting
    Stream<Map.Entry<GoalNode, Spot>> causes(
            final GoalNode root, final Map<GoalNode, Spot> level, final GapChain.Link miss) {
        final var isPartMissing =
                root.getGoal().getBinding().isBuilt() && !miss.getGoal().equals(root);
        return level.entrySet().stream()
                .filter(entry -> !isPartMissing || !entry.getKey().equals(root));
    }

    // The same place: a reason about a list says nothing about a missing conversion of its elements.
    @VisibleForTesting
    boolean isAt(final Spot spot, final Spot other) {
        return spot.getPath().equals(other.getPath()) && spot.getParts().equals(other.getParts());
    }

    // The texts of the first level that has one, in the order of the texts.
    @VisibleForTesting
    Optional<Map<String, Reason>> nearest(
            final Stream<Stream<Map.Entry<GoalNode, Spot>>> levels, final Predicate<Refusal> selected) {
        return levels.map(level -> texts(
                        level.collect(toMap(
                                Map.Entry::getKey, Map.Entry::getValue, (first, second) -> first, LinkedHashMap::new)),
                        selected))
                .filter(texts -> !texts.isEmpty())
                .findFirst();
    }

    @VisibleForTesting
    Map<String, Reason> texts(final Map<GoalNode, Spot> goals, final Predicate<Refusal> selected) {
        return goals.entrySet().stream()
                .flatMap(goal -> goal.getKey().getRefusals().stream()
                        .filter(selected)
                        .flatMap(refusal -> refusal.getReason().apply(goal.getValue()).stream()
                                .map(text -> Map.entry(text, new Reason(refusal, goal.getValue())))))
                .collect(toMap(Map.Entry::getKey, Map.Entry::getValue, (first, second) -> first, TreeMap::new));
    }

    // A refusal that applies, with the place of its goal.
    @Value
    static class Reason {
        Refusal refusal;
        Spot spot;
    }
}
