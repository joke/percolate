package io.github.joke.percolate.processor.internal.graph;

import java.util.ArrayList;
import java.util.List;

public interface Location {

    // A child target location one segment below the dotted parentPath, named childName.
    static Location child(final String parentPath, final String childName) {
        final var segments = new ArrayList<String>();
        if (!parentPath.isEmpty()) {
            segments.addAll(List.of(parentPath.split("\\.", -1)));
        }
        segments.add(childName);
        return new TargetLocation(new TargetPath(List.copyOf(segments)));
    }

    // The resolution mode of the Value at this location (demand-driven-expansion D1): FREE for target values and
    // conversion intermediates (the full strategy set may produce them), ACCESS for multi-segment source-path
    // values (produced forward by target-bound descent — a base case for expansion, never re-demanded by walking
    // the parent backward), LEAF for single-segment source-path parameter roots and container element roots (base
    // cases — no expansion), and CONSTANT for literal origins. The work-list dispatch and the cost base-case rule
    // key off this mode, not instanceof on the concrete Location types.
    //
    // ACCESS stays distinct from LEAF: only a LEAF is a free supply root (a producerless LEAF costs zero), whereas
    // a producerless ACCESS is unreachable. Forward target-bound descent lands every ACCESS Value with an accessor
    // producer, so a producerless ACCESS does not arise in practice; the cost base-case rule keeps the distinction
    // as a safety guard.
    enum Role {
        FREE,
        ACCESS,
        LEAF,
        CONSTANT
    }

    Role role();

    // Returns this location's contribution to the node id string. For SourceLocation this encodes the access path
    // segments; for TargetLocation this encodes the target path segments and whether it is a
    // step; for ElementLocation this returns "elem".
    String segment();

    // The slot name this location binds under: its last path segment, or the element role; empty when absent.
    String slotName();

    // Whether other is at the same place. A declared target and a step to it are at the same place.
    default boolean isSamePlace(final Location other) {
        return equals(other);
    }

    // Whether this location is a method's return root: the empty-path target location.
    default boolean isReturnRoot() {
        return false;
    }
}
