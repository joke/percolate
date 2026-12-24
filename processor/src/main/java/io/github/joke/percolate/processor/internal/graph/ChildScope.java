package io.github.joke.percolate.processor.internal.graph;

import java.util.Optional;
import java.util.stream.Stream;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Stream.concat;
import static lombok.AccessLevel.PACKAGE;

// The scope of one element of a source, at one target of its parent scope. The transform of the element is a plan with
// the same shape as a method body: an element input in, a result out. An element edge connects that result to each
// operation in the parent scope that needs it; the scope itself knows its parent and its target, but no operation.
//
// The element input is a declaration. Its LEAF Value is materialised only if the plan of the element sources from it
// (an
// element that is mapped to a constant never needs one), while the lambda variable is always made from the declaration.
//
// Equality is instance identity: MapperGraph has exactly one object for each scope.
@RequiredArgsConstructor(access = PACKAGE)
public final class ChildScope implements Scope {

    private final Scope parentScope;

    // The place in the parent scope whose element this scope makes.
    @Getter
    private final TargetPath target;

    // The declaration of the element, materialised lazily like a method parameter.
    @Getter
    private final InputDecl elementInput;

    // The source that the element stands for, if this is the scope of a null-safe mapping. Such a scope keeps the
    // bindings of its parent. Empty for the element of a container.
    @Getter
    private final Optional<AddValue> nullSafeSource;

    private final String encoded;

    // The element; in a null-safe mapping also the inputs of the parent, except the one that the element shadows.
    @Override
    public Stream<InputDecl> inputDecls() {
        final var element = Stream.of(elementInput);
        return nullSafeSource.isEmpty()
                ? element
                : concat(element, parentScope.inputDecls().filter(this::isVisible));
    }

    @VisibleForTesting
    boolean isVisible(final InputDecl inherited) {
        return !inherited.getName().equals(elementInput.getName());
    }

    @Override
    public Scope bindingScope() {
        return nullSafeSource.isEmpty() ? this : parentScope.bindingScope();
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
