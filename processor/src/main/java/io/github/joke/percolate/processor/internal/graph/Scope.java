package io.github.joke.percolate.processor.internal.graph;

import java.util.Optional;
import java.util.stream.Stream;

// A node of the scope tree: the mapper scope at the root, method scopes beneath it, and the ChildScope of each element
// beneath the scope that the element is mapped in. A Dep edge stays in one scope, with one exception: an element edge
// goes from the result in a child scope to each operation of the parent scope that needs it.
public interface Scope {
    String encode();

    // The parent scope, or empty at the tree root.
    default Optional<Scope> parent() {
        return Optional.empty();
    }

    // The scope whose declared bindings apply here: this one, unless it is the scope of a null-safe mapping.
    default Scope bindingScope() {
        return this;
    }

    // This scope's base-case input declarations (graph-expansion "Scopes declare base-case inputs uniformly",
    // design D5 of change decouple-engine-from-strategy-semantics): a method scope yields one per parameter, a
    // child (element) scope its single element input, the mapper root none (the default). Each declaration already
    // carries its resolved nullness, a name, and a Visibility — Scope takes no nullness-resolving callback and
    // reads no annotation. Declarations are lazy: the driver materialises one into a LEAF source Value only when a
    // port reuses it, so an unreferenced input never enters the graph. A BY_TYPE port only ever matches a scope's
    // own declarations; a BY_NAME port additionally walks to the nearest ancestor declaring the name
    // Visibility.INHERITED.
    default Stream<InputDecl> inputDecls() {
        return Stream.empty();
    }
}
