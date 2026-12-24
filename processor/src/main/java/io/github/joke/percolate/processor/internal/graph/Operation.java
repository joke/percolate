package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.processor.model.FieldReceiver;
import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.MemberRequest;
import io.github.joke.percolate.spi.MethodCandidate;
import io.github.joke.percolate.spi.Port;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.Getter;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.System.identityHashCode;
import static lombok.AccessLevel.NONE;

// A single production (constructor call, accessor, conversion, container operation, constant): the AND-kind
// vertex of the bipartite graph — it is usable only when every port of its ordered Port signature is fed. The
// operation owns the consumer contract (the former edge-carried Slot), its codegen, its weight, and a partial
// flag (true when the production may throw on a structurally-valid input — e.g. the parsing of a text or a blocking
// read — which the plan-extraction totality rule deprioritises). Its label is the strategy-supplied,
// fully-typed production description (e.g. int→long) — never the codegen handle's runtime class. A container
// element mapping additionally owns a ChildScope whose param/return roots are the only coupling between the
// child plan and this operation.
//
// Equality is instance identity; the graph-assigned seq keeps .id() deterministic for ordering and rendering.
@Getter
public final class Operation implements GraphVertex {

    private final int seq;
    private final String label;
    private final Codegen codegen;
    private final int weight;
    private final boolean partial;
    private final List<Port> ports;
    private final Scope scope;
    private final Optional<ChildScope> childScope;
    private final Set<DirectiveInput> consumed;
    private final List<MemberRequest> memberRequests;
    private final Optional<MethodCandidate> callTarget;

    @Getter(NONE)
    private final String identifier;

    @SuppressWarnings("PMD.ExcessiveParameterList")
    Operation(
            final int seq,
            final String label,
            final Codegen codegen,
            final int weight,
            final boolean partial,
            final List<Port> ports,
            final Scope scope,
            final boolean ownsChildScope,
            final Set<DirectiveInput> consumed,
            final List<MemberRequest> memberRequests,
            final Optional<MethodCandidate> callTarget) {
        this.seq = seq;
        this.label = label;
        this.codegen = codegen;
        this.weight = weight;
        this.partial = partial;
        this.ports = List.copyOf(ports);
        this.scope = scope;
        this.identifier = scope.encode() + "::op" + seq + "::" + label;
        this.childScope = ownsChildScope ? Optional.of(new ChildScope(this, scope)) : Optional.empty();
        this.consumed = Set.copyOf(consumed);
        this.memberRequests = List.copyOf(memberRequests);
        this.callTarget = callTarget;
    }

    // The position in uses of the type whose method this operation calls; 0 for each other operation.
    @VisibleForTesting
    int origin() {
        return callTarget
                .map(MethodCandidate::getReceiver)
                .filter(FieldReceiver.class::isInstance)
                .map(FieldReceiver.class::cast)
                .map(FieldReceiver::getPosition)
                .orElse(0);
    }

    @Override
    public String id() {
        return identifier;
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
