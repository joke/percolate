package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.Nullability;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.Getter;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Stream.concat;

// The scope of one element of a source, at one target of its parent scope. The transform of the element is a plan with
// the same shape as a method body: an element input in, a result out. An element edge connects that result to each
// operation in the parent scope that needs it; the scope itself knows its parent and its target, but no operation.
//
// The element input is a declaration. Its LEAF Value is materialised only if the plan of the element sources from it:
// an element that is mapped to a constant never needs one. The lambda variable always comes from the declaration.
//
// Its identity is the parent scope, the path of the target, and the type and nullness of the element; for a null-safe
// mapping also the source. Several operations on the same element at the same target thus use one scope. Equality is
// instance identity, because MapperGraph has exactly one object for each scope.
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

    ChildScope(
            final Scope parentScope,
            final TargetPath target,
            final InputDecl elementInput,
            final Optional<AddValue> nullSafeSource) {
        this.parentScope = parentScope;
        this.target = target;
        this.elementInput = elementInput;
        this.nullSafeSource = nullSafeSource;
        this.encoded = parentScope.encode() + "::elem[" + target + "]::"
                + typeText(elementInput.getType(), elementInput.getNullness())
                + nullSafeSource.map(this::sourceText).orElse("");
    }

    @VisibleForTesting
    String sourceText(final AddValue source) {
        return "::for " + source.getLocation().segment() + "::" + typeText(source.getType(), source.getNullness());
    }

    @VisibleForTesting
    String typeText(final TypeMirror type, final Nullability nullness) {
        return type + "::" + nullness;
    }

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
