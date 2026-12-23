package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.MethodScope;
import io.github.joke.percolate.processor.internal.graph.Refusal;
import io.github.joke.percolate.processor.internal.graph.Scope;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.processor.model.GoalSpec;
import io.github.joke.percolate.spi.Subjects;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.lang.model.element.ExecutableElement;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.String.join;
import static java.util.stream.Collectors.toUnmodifiableList;

// The refusal for a return value whose source the author did not declare (design D3 of change associate-by-name). A
// conversion mints its intermediates at the same location, so each demand there carries the refusal, and the error for
// a list never names a Stream. It has an effect only if no plan exists, thus a value that needs no source stays valid.
@RequiredArgsConstructor
final class MissingSource {

    private final Map<Scope, GoalSpec> goalSpecs;
    private final ImplicitSource implicitSource;

    @VisibleForTesting
    Optional<Refusal> refusalFor(final Value demand) {
        final var scope = demand.getScope();
        if (!(scope instanceof MethodScope) || !demand.getLoc().isReturnRoot() || hasDeclaredSupply(scope)) {
            return Optional.empty();
        }
        final var method = ((MethodScope) scope).getMethod().getMethod();
        return Optional.of(
                new Refusal(Subjects.of(method, null, null), message(scope.encode(), parameterNames(method))));
    }

    // Whether the author declared what the return value of scope is made from: a directive, its children, or the
    // implicit source.
    @VisibleForTesting
    boolean hasDeclaredSupply(final Scope scope) {
        final var goalSpec = goalSpecs.getOrDefault(scope, GoalSpec.empty());
        return goalSpec.isReturnValueBound()
                || !goalSpec.declaredChildren("").isEmpty()
                || implicitSource.of(scope).isPresent();
    }

    @VisibleForTesting
    List<String> parameterNames(final ExecutableElement method) {
        return method.getParameters().stream()
                .map(parameter -> parameter.getSimpleName().toString())
                .collect(toUnmodifiableList());
    }

    // Names the method, because a deferred error is positioned at the mapper type.
    @VisibleForTesting
    String message(final String method, final List<String> parameterNames) {
        if (parameterNames.isEmpty()) {
            return "the return value of " + method + " has no source, because the method has no parameter";
        }
        return "the source of the return value of " + method + " is not declared. Name one of its parameters ("
                + join(", ", parameterNames) + "), for example with @Map(source = \"" + parameterNames.get(0)
                + "\")";
    }
}
