package io.github.joke.percolate.processor;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashSet;
import java.util.Set;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;

import static java.util.Collections.unmodifiableSet;

// The types that were a root type of a round, and thus come from a source of the compilation, by qualified name. The
// names are kept, because an element goes stale in a later round.
@Singleton
@NoArgsConstructor(onConstructor_ = @Inject)
public class SourceTypes {

    private final Set<String> names = new HashSet<>();

    public void add(final Set<TypeElement> rootTypes) {
        rootTypes.forEach(type -> names.add(type.getQualifiedName().toString()));
    }

    public boolean contains(final String qualifiedName) {
        return names.contains(qualifiedName);
    }

    public Set<String> names() {
        return unmodifiableSet(names);
    }
}
