package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.processor.internal.graph.GoalKey;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.conversion.Premise;
import io.github.joke.percolate.spi.conversion.Rule;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.FROM;
import static java.util.stream.Stream.concat;

// What no strategy is permitted to do, because the selection or the end of the search depends on it. Each violation is
// an error that names the strategy, and the offer is dropped.
@RequiredArgsConstructor
class SearchLimits {

    private final TypeDepth typeDepth;
    private final Consumer<Diagnostic> report;
    private final Set<String> reported = new LinkedHashSet<>();

    // A negative weight would make a longer plan cheaper.
    @VisibleForTesting
    boolean permitsWeight(final Class<? extends Extension> strategy, final int weight) {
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
    @VisibleForTesting
    boolean permitsDepth(final GoalKey goal, final Class<? extends Extension> strategy, final Rule rule) {
        final var tooDeep =
                rule.getCall().isPresent() ? Optional.<TypeUse>empty() : tooDeep(goal.getCeiling() + 1, rule);
        tooDeep.ifPresent(type -> reportOnce(
                strategy,
                "strategy " + strategy.getName() + " demands " + type.text() + " to make "
                        + goal.target().text() + ". This type is nested too deeply, so the search would not end"));
        return tooDeep.isEmpty();
    }

    @VisibleForTesting
    Optional<TypeUse> tooDeep(final int limit, final Rule rule) {
        return rule.getPremises().stream()
                .flatMap(this::demanded)
                .filter(type -> typeDepth.of(type) > limit)
                .findFirst();
    }

    // The types for which the premise creates a goal. A member has a declared type of its own.
    @VisibleForTesting
    Stream<TypeUse> demanded(final Premise premise) {
        final var kind = premise.getKind();
        return kind == FROM || premise.isScoped()
                ? concat(Stream.of(premise.getType()), premise.getVariable().stream())
                : Stream.empty();
    }

    @VisibleForTesting
    void reportOnce(final Class<? extends Extension> strategy, final String message) {
        if (reported.add(strategy.getName())) {
            report.accept(error(none(), message).asPermanent());
        }
    }
}
