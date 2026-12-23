package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.AddValue;
import io.github.joke.percolate.processor.internal.graph.InputDecl;
import io.github.joke.percolate.processor.internal.graph.MapperGraph;
import io.github.joke.percolate.processor.internal.graph.Scope;
import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.processor.internal.graph.Visibility;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.Port;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.processor.internal.graph.Location.Role.ACCESS;
import static io.github.joke.percolate.processor.internal.graph.Location.Role.LEAF;
import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Source-binding lookup for the expansion driver (demand-driven-expansion D4): given a scope, the in-scope
// source Value that can feed a demanded Port — the directive-pinned source of the demand, or the implicit
// source of the scope (ImplicitSource) materialised on demand as a LEAF through the Applier (inputs are
// declared, not pre-seeded). It also exposes the in-scope source types (declared inputs plus discovered graph
// sources) that grounding-by-match unifies a type-variable port against — never a strategy-facing candidate
// snapshot (the engine sources inputs). The path is uniform across scope kinds: a method parameter and a
// container element root are both just input declarations, with no instanceof test. A cohesive collaborator the
// work-list driver delegates to, so the driver stays the work-list dispatch + Operation landing site.
@RequiredArgsConstructor
final class SourceCandidates {

    private final MapperGraph graph;
    private final Applier applier;
    private final ResolveCtx resolveCtx;
    private final ImplicitSource implicitSource;

    // The in-scope source types — LOCAL inputs plus discovered graph sources — that grounding-by-match unifies a
    // type-variable port against. The declared input types are available without materialising any Value, so a
    // template port grounds without the (producer-facing) candidate snapshot. An INHERITED input is a source only by
    // its name, thus it grounds a template only after a declared path discovered it.
    //
    // The order is stable (graph-expansion "Grounding enumerates source types in a stable order"): Scope.inputDecls
    // streams an ordered List in declaration order, and MapperGraph.valuesIn is sorted by Value.id.
    @VisibleForTesting
    List<TypeMirror> sourceTypes(final Scope scope) {
        return concat(
                        implicitSource.localInputs(scope).stream().map(InputDecl::getType),
                        sourceValues(scope).map(Value::type))
                .collect(toUnmodifiableList());
    }

    // The source Value that can feed port, taken only from the declared supply of the demand (design D1 of change
    // associate-by-name): the source pinned by its own directive, or, for a return root that no directive binds (a
    // mapper method's or an element's), the implicit source of its scope. Any other demand — a constant, or a nested
    // target assembled from its children — draws on no source. The source is known before its type is examined, so a
    // source of another binding or another parameter is never a candidate, whatever its type or cost.
    @VisibleForTesting
    @Nullable
    Value matchingSource(final Value output, final Port port, final @Nullable Value pinnedSource) {
        if (pinnedSource != null) {
            return matchesPort(pinnedSource, port) ? pinnedSource : null;
        }
        return output.getLoc().isReturnRoot() ? materialiseImplicitSource(output.getScope(), port) : null;
    }

    // Whether value can feed port: same type and a non-null source satisfies any nullness.
    @VisibleForTesting
    boolean matchesPort(final Value value, final Port port) {
        return matches(value.type(), value.nullness(), port);
    }

    // The implicit source of scope if it fits port. It enters the graph only then, so an unused parameter never does.
    @VisibleForTesting
    @Nullable
    Value materialiseImplicitSource(final Scope scope, final Port port) {
        return implicitSource
                .of(scope)
                .filter(decl -> matches(decl.getType(), decl.getNullness(), port))
                .map(decl -> applier.apply(
                        graph, new AddValue(scope, decl.getLocation(), decl.getType(), decl.getNullness())))
                .orElse(null);
    }

    // The named Value feeding a BY_NAME port: the declaration named port.getBindingName() in the scope's own
    // declarations, or failing that in the nearest ancestor scope declaring it Visibility.INHERITED (design D5) —
    // materialised at that declaration's own location, but in the requesting scope: a Dep edge never crosses a
    // scope boundary, so a descendant scope consuming an inherited binding gets its own Value at the same location,
    // not the declaring scope's. null when the name is unbound anywhere in the chain, or when it is bound but the
    // binding's type is not assignable to the port's declared type (design Decision 2: verified, not encoded into
    // the name). Either failure is reported by PortSourceResolver's REQUIRE handling — the engine's own concern,
    // not this collaborator's.
    @VisibleForTesting
    @Nullable
    Value byNameSource(final Scope scope, final Port port) {
        return byNameDecl(scope, port.getBindingName())
                .filter(decl -> resolveCtx.isAssignable(decl.getType(), port.getType()))
                .map(decl -> applier.apply(
                        graph, new AddValue(scope, decl.getLocation(), decl.getType(), decl.getNullness())))
                .orElse(null);
    }

    // The declared type of the binding named port.getBindingName(), for a REQUIRE-miss mismatch message.
    @VisibleForTesting
    Optional<TypeMirror> byNameDeclaredType(final Scope scope, final Port port) {
        return byNameDecl(scope, port.getBindingName()).map(InputDecl::getType);
    }

    // scope's own declaration named name, else the nearest ancestor's INHERITED one.
    @VisibleForTesting
    Optional<InputDecl> byNameDecl(final Scope scope, final String name) {
        return ownNamedDecl(scope, name).or(() -> inheritedAncestorDecl(scope, name));
    }

    @VisibleForTesting
    Optional<InputDecl> ownNamedDecl(final Scope scope, final String name) {
        return scope.inputDecls().filter(decl -> decl.getName().equals(name)).findFirst();
    }

    // Walks scope's ancestor chain for the nearest INHERITED declaration named name.
    @VisibleForTesting
    Optional<InputDecl> inheritedAncestorDecl(final Scope scope, final String name) {
        return scope.parent()
                .flatMap(parent -> ownInheritedDecl(parent, name).or(() -> inheritedAncestorDecl(parent, name)));
    }

    @VisibleForTesting
    Optional<InputDecl> ownInheritedDecl(final Scope scope, final String name) {
        return scope.inputDecls()
                .filter(decl -> decl.getVisibility() == Visibility.INHERITED
                        && decl.getName().equals(name))
                .findFirst();
    }

    @VisibleForTesting
    Stream<Value> sourceValues(final Scope scope) {
        return graph.valuesIn(scope).filter(this::isSourceRole);
    }

    // ACCESS (a descended source-path value) and LEAF (a parameter or element root) are the two roles a value
    // may hold to feed a port; FREE and CONSTANT are not sources.
    @VisibleForTesting
    boolean isSourceRole(final Value value) {
        final var role = value.getLoc().role();
        return role == ACCESS || role == LEAF;
    }

    // Whether a source of (type, nullness) can feed port: same type, non-null satisfies any.
    @VisibleForTesting
    boolean matches(final TypeMirror sourceType, final Nullability sourceNullness, final Port port) {
        final var nullnessClash = port.getNullness() == NON_NULL && sourceNullness == NULLABLE;
        return !nullnessClash && resolveCtx.isSameType(sourceType, port.getType());
    }
}
