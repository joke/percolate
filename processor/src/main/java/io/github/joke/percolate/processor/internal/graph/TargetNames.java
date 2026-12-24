package io.github.joke.percolate.processor.internal.graph;

import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The words that an error uses for a value: the target as the author wrote it, and the mapper method. The position of a
// transient error is the mapper type, thus the text must name both.
@NoArgsConstructor
public final class TargetNames {

    // For example: the target 'name' in map(examples.User).
    public String describe(final Value value) {
        return place(value) + " in " + methodScope(value.getScope()).encode();
    }

    // The description of a target that the author declared. Empty for a step: it is at the place of a target, but its
    // type and nullness come from a conversion.
    public Optional<String> declaredTarget(final Value value) {
        return isDeclared(value) ? Optional.of(describe(value)) : Optional.empty();
    }

    // Whether value is an element of a container, or a part of it, so that no binding describes it.
    public boolean isElement(final Value value) {
        return value.getScope().bindingScope() instanceof ChildScope;
    }

    @VisibleForTesting
    boolean isDeclared(final Value value) {
        return value.getLoc() instanceof TargetLocation && !((TargetLocation) value.getLoc()).isStep();
    }

    @VisibleForTesting
    String place(final Value value) {
        if (value.getScope() instanceof ChildScope) {
            return childPlace((ChildScope) value.getScope());
        }
        return value.getLoc() instanceof TargetLocation
                ? targetPlace(((TargetLocation) value.getLoc()).getPath())
                : "the source '" + value.getLoc().slotName() + "'";
    }

    // A value in a child scope is an element of the target of that scope, or the target itself in a null-safe mapping.
    @VisibleForTesting
    String childPlace(final ChildScope child) {
        final var parent = child.parent().orElseThrow();
        final var target =
                parent instanceof ChildScope ? childPlace((ChildScope) parent) : targetPlace(child.getTarget());
        return child.getNullSafeSource().isPresent() ? target : "an element of " + target;
    }

    @VisibleForTesting
    String targetPlace(final TargetPath path) {
        final var declared = path.declared().toString();
        return declared.isEmpty() ? "the return value" : "the target '" + declared + "'";
    }

    @VisibleForTesting
    Scope methodScope(final Scope scope) {
        return scope instanceof ChildScope ? methodScope(scope.parent().orElseThrow()) : scope;
    }
}
