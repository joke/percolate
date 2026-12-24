package io.github.joke.percolate.processor.internal.graph;

import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;

import static java.lang.System.identityHashCode;
import static lombok.AccessLevel.PRIVATE;

// A pure dependency edge of the bipartite graph — payload only, carrying no endpoints (topology is maintained
// solely by the graph and supplied at mutation time). A Dep into an Operation carries the .portId it feeds; a
// Dep into a Value (from its producer Operation) carries none. An element edge is a Dep from the result in a child
// scope into the Operation of the parent scope that needs it for each element; it feeds no port. A Dep carries no
// codegen, weight, or consumer slot — function payload lives on the Operation vertex.
//
// Equality is instance identity: parallel Deps from one Value into two ports of one Operation are distinct edge
// instances distinguished by their port id.
@Getter
@ToString
@RequiredArgsConstructor(access = PRIVATE)
public final class Dep {

    private final Optional<String> portId;
    private final boolean elementEdge;

    // A dependency feeding the named port of an Operation.
    public static Dep port(final String portId) {
        return new Dep(Optional.of(portId), false);
    }

    // The output dependency from a producer Operation into the Value it produces.
    public static Dep output() {
        return new Dep(Optional.empty(), false);
    }

    // The dependency of an Operation on the result for each element. The only one that goes from a scope to its parent.
    public static Dep element() {
        return new Dep(Optional.empty(), true);
    }

    @Override
    public boolean equals(final Object o) {
        return this == o;
    }

    @Override
    public int hashCode() {
        return identityHashCode(this);
    }
}
