package io.github.joke.percolate.processor.internal.graph;

import lombok.AllArgsConstructor;
import lombok.Value;

import static io.github.joke.percolate.processor.internal.graph.Location.Role.FREE;

// A place in the target. It is either a target that the author declared (the return value, a member, an argument or an
// element), or a step of the conversion to it, whose type comes from a strategy. Both are at the same place, but they
// are
// never the same value, so what a demand is does not depend on the operations that use it.
@Value
@AllArgsConstructor
public class TargetLocation implements Location {
    TargetPath path;
    boolean step;

    // A declared target.
    public TargetLocation(final TargetPath path) {
        this(path, false);
    }

    // The step of a conversion at the same place.
    public TargetLocation asStep() {
        return new TargetLocation(path, true);
    }

    @Override
    public Role role() {
        return FREE;
    }

    @Override
    public String segment() {
        return (step ? "step[" : "tgt[") + path + "]";
    }

    @Override
    public String slotName() {
        return path.lastSegment();
    }

    @Override
    public boolean isReturnRoot() {
        return path.getSegments().isEmpty();
    }

    @Override
    public boolean isSamePlace(final Location other) {
        return other instanceof TargetLocation && path.equals(((TargetLocation) other).path);
    }
}
