package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.spi.Subject;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Derives the declarations of a reverse from the neutral facts of its first method (design D1 of change
// add-reverse-mapping), so the declarations of each reader are reversed. It reads no annotation and no type.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class ReverseDerivation {

    private final MethodSources sources;
    private final LineReader reader;
    private final BindReversal binds;
    private final InputReversal inputs;
    private final FillReversal fills;
    private final IgnoreReversal ignores;
    private final BranchReversal branches;

    // Both methods have exactly one parameter that is not ambient; the selection ensures it.
    @VisibleForTesting
    Derived derive(final MethodDirectives first, final MethodDirectives own, final Subject subject) {
        final var reversed = new Reversed(
                first, own, sources.names(first).get(0), sources.names(own).get(0), sources.ambient(first), subject);
        final var lines = reader.lines(first);
        final var derived = new Derived();
        branches.reverse(reversed, derived);
        binds.reverse(reversed, lines, derived);
        fills.reverse(reversed, lines, derived);
        ignores.reverse(reversed, lines, derived);
        inputs.refuseRepeated(reversed, derived);
        return derived;
    }

    // The own declarations of the reverse with the derived ones. The levels stay its own.
    @VisibleForTesting
    MethodDirectives merged(final MethodDirectives own, final Derived derived) {
        final var all = new LinkedHashMap<>(own.getInputsByTarget());
        derived.getInputs()
                .forEach(added -> all.merge(added.getTarget(), List.of(added.getInput()), (first, second) -> concat(
                                first.stream(), second.stream())
                        .collect(toUnmodifiableList())));
        return new MethodDirectives(
                own.getMethod(),
                concat(own.getBinds().stream(), derived.getBinds().stream()).collect(toUnmodifiableList()),
                all,
                own.getScopeInputOverrides(),
                own.getIgnoredTargets(),
                own.getMethods(),
                concat(own.getBranches().stream(), derived.getBranches().stream())
                        .collect(toUnmodifiableList()),
                concat(own.getFills().stream(), derived.getFills().stream()).collect(toUnmodifiableList()),
                concat(own.getIgnoredSources().stream(), derived.getIgnored().stream())
                        .collect(toUnmodifiableList()),
                own.getLevels());
    }
}
