package io.github.joke.percolate.processor;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Collections.unmodifiableSet;

// The types that were a root type of a round, and thus come from a source of the compilation, by qualified name. The
// names are kept, because an element goes stale in a later round.
@Singleton
@NoArgsConstructor(onConstructor_ = @Inject)
public class SourceTypes {

    private final Set<String> seen = new HashSet<>();

    public void add(final Set<TypeElement> rootTypes) {
        rootTypes.forEach(type -> seen.add(type.getQualifiedName().toString()));
    }

    public boolean contains(final String qualifiedName) {
        return seen.contains(qualifiedName);
    }

    // Whether the outermost class of the element is a source of the compilation.
    public boolean declares(final Element element) {
        return outermost(element)
                .filter(type -> contains(type.getQualifiedName().toString()))
                .isPresent();
    }

    @VisibleForTesting
    Optional<TypeElement> outermost(final Element element) {
        var outermost = Optional.<TypeElement>empty();
        for (var current = element; current != null; current = current.getEnclosingElement()) {
            if (current instanceof TypeElement) {
                outermost = Optional.of((TypeElement) current);
            }
        }
        return outermost;
    }

    public Set<String> names() {
        return unmodifiableSet(seen);
    }
}
