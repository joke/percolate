package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.TypeUse;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

// What no strategy is permitted to do, because the selection or the end of the search depends on it. Each violation is
// an error that names the strategy, and the offer is dropped.
@RequiredArgsConstructor
class SearchLimits {

    private final TypeDepth typeDepth;
    private final Consumer<Diagnostic> report;
    private final Set<String> reported = new LinkedHashSet<>();

    // A negative weight would make a longer plan cheaper.
    boolean permitsWeight(final Class<? extends ExpansionStrategy> strategy, final int weight) {
        if (weight >= 0) {
            return true;
        }
        reportOnce(
                strategy,
                "strategy " + strategy.getName() + " offers the negative weight " + weight + ". A weight is 0 or more");
        return false;
    }

    // A rule can demand only a type that is a part of a declared type, or one container level around it (design D4 of
    // change conversion-goals). The parameters of a method are declared types.
    boolean permitsDepth(final GoalKey goal, final Class<? extends ExpansionStrategy> strategy, final Rule rule) {
        final var tooDeep =
                rule.getCall().isPresent() ? Optional.<TypeUse>empty() : tooDeep(goal.getCeiling() + 1, rule);
        tooDeep.ifPresent(type -> reportOnce(
                strategy,
                "strategy " + strategy.getName() + " demands " + type.text() + " to make "
                        + goal.target().text() + ". This type is nested too deeply, so the search would not end"));
        return tooDeep.isEmpty();
    }

    Optional<TypeUse> tooDeep(final int limit, final Rule rule) {
        return rule.getPremises().stream()
                .flatMap(this::demanded)
                .filter(type -> typeDepth.of(type) > limit)
                .findFirst();
    }

    // The types for which the premise creates a goal. A member has a declared type of its own.
    Stream<TypeUse> demanded(final Premise premise) {
        final var kind = premise.getKind();
        return kind == Premise.Kind.FROM || premise.isScoped()
                ? Stream.concat(Stream.of(premise.getType()), premise.getVariable().stream())
                : Stream.empty();
    }

    void reportOnce(final Class<? extends ExpansionStrategy> strategy, final String message) {
        if (reported.add(strategy.getName())) {
            report.accept(Diagnostic.error(Subjects.none(), message).asPermanent());
        }
    }
}
