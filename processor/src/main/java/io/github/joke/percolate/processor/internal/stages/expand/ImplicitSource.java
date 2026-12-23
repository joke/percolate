package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.InputDecl;
import io.github.joke.percolate.processor.internal.graph.Scope;
import io.github.joke.percolate.processor.model.GoalSpec;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.internal.graph.Visibility.LOCAL;
import static java.util.stream.Collectors.toUnmodifiableList;

// The source that a return value or a container element draws on without a declared source path (design D1 of change
// associate-by-name): the only LOCAL input of its scope. A name connects a source to a target, so neither type, cost
// nor order selects one of several inputs, and an INHERITED input is a source only by its name.
@RequiredArgsConstructor
final class ImplicitSource {

    private final Map<Scope, GoalSpec> goalSpecs;

    // Empty if a directive binds the return value, for example to a constant, or if the author must name the source.
    @VisibleForTesting
    Optional<InputDecl> of(final Scope scope) {
        if (goalSpecs.getOrDefault(scope.bindingScope(), GoalSpec.empty()).isReturnValueBound()) {
            return Optional.empty();
        }
        final var inputs = localInputs(scope);
        return inputs.size() == 1 ? Optional.of(inputs.get(0)) : Optional.empty();
    }

    @VisibleForTesting
    List<InputDecl> localInputs(final Scope scope) {
        return scope.inputDecls().filter(decl -> decl.getVisibility() == LOCAL).collect(toUnmodifiableList());
    }
}
