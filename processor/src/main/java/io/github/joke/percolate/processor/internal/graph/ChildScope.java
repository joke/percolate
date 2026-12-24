package io.github.joke.percolate.processor.internal.graph;

import java.util.Optional;
import java.util.stream.Stream;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static java.util.Objects.requireNonNull;
import static java.util.stream.Stream.concat;

// The element scope owned by a scope-owning Operation (a container element mapping): the per-element transform
// is a child plan with the same shape as a method body — an element input (declared, materialised lazily like
// any scope input) in, an element return-root Value out. The owning Operation is the only coupling between this
// scope and its parent; no Dep edge ever crosses the boundary.
//
// When the owning Operation lands, MapperGraph mints the return-root Value eagerly (it is the child plan's
// demand, folded into the owning Operation's cost) and records the element InputDecl. The element's LEAF Value
// is materialised lazily only if the child plan sources from it — an element mapped to a constant never mints
// one — while its binding (the lambda variable) is still emitted from the declaration. Both are set exactly
// once.
public final class ChildScope implements Scope {

    private final Operation owner;
    private final Scope parentScope;
    private final String encoded;
    private @Nullable Value returnRoot;
    private @Nullable InputDecl elementInput;
    private @Nullable AddValue ownerSource;

    ChildScope(final Operation owner, final Scope parentScope) {
        this.owner = owner;
        this.parentScope = parentScope;
        this.encoded = owner.id() + "::elem";
    }

    public Operation getOwner() {
        return owner;
    }

    // The element return-root: the child plan's demand, required SAT for the owning Operation to be SAT.
    public Value getReturnRoot() {
        return requireNonNull(returnRoot, "child scope roots are minted when the owning Operation lands");
    }

    // The element input declaration: base-case SAT within this scope, materialised lazily like a method parameter.
    public InputDecl getElementInput() {
        return requireNonNull(elementInput, "child scope roots are minted when the owning Operation lands");
    }

    // The source of the owner that the element stands for, or empty when this child has no binding of its owner.
    public Optional<AddValue> getOwnerSource() {
        return Optional.ofNullable(ownerSource);
    }

    @VisibleForTesting
    void initialise(
            final Value newReturnRoot, final InputDecl newElementInput, final @Nullable AddValue newOwnerSource) {
        if (returnRoot != null || elementInput != null) {
            throw new IllegalStateException("child scope roots are set exactly once");
        }
        this.returnRoot = newReturnRoot;
        this.elementInput = newElementInput;
        this.ownerSource = newOwnerSource;
    }

    // The element input declaration, set when the owning Operation lands; with the binding of its owner also the
    // inputs of the parent, except the one that the element shadows.
    @Override
    public Stream<InputDecl> inputDecls() {
        final var element = getElementInput();
        if (ownerSource == null) {
            return Stream.of(element);
        }
        return concat(Stream.of(element), parentScope.inputDecls().filter(decl -> !decl.getName()
                .equals(element.getName())));
    }

    @Override
    public Scope bindingScope() {
        return ownerSource == null ? this : parentScope.bindingScope();
    }

    @Override
    public String encode() {
        return encoded;
    }

    @Override
    public Optional<Scope> parent() {
        return Optional.of(parentScope);
    }
}
