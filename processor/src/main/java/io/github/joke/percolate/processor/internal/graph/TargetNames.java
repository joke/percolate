package io.github.joke.percolate.processor.internal.graph;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The words that an error uses for a value: the target as the author wrote it, and the mapper method. The position of a
// transient error is the mapper type, thus the text must name both.
@RequiredArgsConstructor
public final class TargetNames {

    private final MapperGraph graph;

    // For example: the target 'name' in map(examples.User).
    public String describe(final Value value) {
        return place(value) + " in " + methodScope(value.getScope()).encode();
    }

    // The description of a target that the author declared. Empty for a step: it is at the place of a target, but its
    // type
    // and nullness come from a conversion.
    public Optional<String> declaredTarget(final Value value) {
        return isDeclared(value) ? Optional.of(describe(value)) : Optional.empty();
    }

    @VisibleForTesting
    boolean isDeclared(final Value value) {
        return value.getLoc() instanceof TargetLocation && !((TargetLocation) value.getLoc()).isStep();
    }

    @VisibleForTesting
    String place(final Value value) {
        return value.getScope() instanceof ChildScope
                ? childPlace((ChildScope) value.getScope())
                : locationPlace(value);
    }

    // A value in a child scope is an element of the target that the owner makes, unless the child has the binding of
    // the owner.
    @VisibleForTesting
    String childPlace(final ChildScope child) {
        final var owner = place(graph.outputOf(child.getOwner()).orElseThrow());
        return child.getOwnerSource().isPresent() ? owner : "an element of " + owner;
    }

    @VisibleForTesting
    String locationPlace(final Value value) {
        if (!(value.getLoc() instanceof TargetLocation)) {
            return "the source '" + value.getLoc().slotName() + "'";
        }
        final var path = ((TargetLocation) value.getLoc()).getPath().declared().toString();
        return path.isEmpty() ? "the return value" : "the target '" + path + "'";
    }

    @VisibleForTesting
    Scope methodScope(final Scope scope) {
        return scope instanceof ChildScope
                ? methodScope(((ChildScope) scope).getOwner().getScope())
                : scope;
    }
}
