package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.Nullability;
import java.util.ArrayList;
import java.util.List;
import javax.lang.model.type.TypeMirror;
import lombok.Getter;

import static java.lang.System.identityHashCode;
import static java.util.Collections.unmodifiableList;
import static lombok.AccessLevel.NONE;

// A typed variable at a Location: the OR-kind vertex of the bipartite graph — it is producible by any one of
// its inbound producer Operations. Identity is dedup-by-key: MapperGraph.valueFor get-or- creates one instance
// per (scope, location, type, nullness), so type-identical demands share a Value and type- or nullness-
// divergent demands stay distinct (nullness is part of identity — under JSpecify, String! and String? are
// different types).
//
// Type and nullness are part of the identity, so they are set at creation and never change. A Value carries no group
// labels, no directive, no codegen, and no weight — only, additionally, the Refusals recorded against it (design D2 of
// change decouple-engine-from-strategy-semantics): what a strategy or the engine itself declined to produce here, and
// why.
@Getter
public final class Value implements GraphVertex {

    private final Location loc;
    private final Scope scope;
    private final TypeMirror type;
    private final Nullability nullness;

    @Getter(NONE)
    private final String identifier;

    @Getter(NONE)
    private final List<Refusal> inadmissible = new ArrayList<>();

    Value(final Location loc, final Scope scope, final TypeMirror type, final Nullability nullness) {
        this.loc = loc;
        this.scope = scope;
        this.type = type;
        this.nullness = nullness;
        this.identifier = scope.encode() + "::" + loc.segment() + "::" + type + "::" + nullness.name();
    }

    // Records a refusal against this demand: what could not produce it here, and why.
    public void addInadmissible(final Refusal refusal) {
        inadmissible.add(refusal);
    }

    // The refusals recorded against this demand, in recording order.
    public List<Refusal> getInadmissible() {
        return unmodifiableList(inadmissible);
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
