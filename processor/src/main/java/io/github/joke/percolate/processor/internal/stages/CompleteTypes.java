package io.github.joke.percolate.processor.internal.stages;

import io.github.joke.percolate.processor.Diagnostic;
import jakarta.inject.Inject;
import java.util.stream.Stream;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.util.stream.Stream.concat;
import static javax.lang.model.type.TypeKind.ERROR;

// Whether each supertype of a class exists. A class with a supertype that does not exist yet lacks its inherited
// members, without any error of its own, so it is reported and a later round asks again.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class CompleteTypes {

    private final Types types;

    public boolean hasAllSupertypes(final TypeElement type) {
        return concat(Stream.of(type.getSuperclass()), type.getInterfaces().stream())
                .allMatch(supertype -> supertype.getKind() != ERROR
                        && (!(supertype instanceof DeclaredType)
                                || hasAllSupertypes((TypeElement) types.asElement(supertype))));
    }

    // Transient: a later round can create the supertype, and then the class is complete.
    public Diagnostic incomplete(final TypeElement type) {
        return error(
                none(),
                "a supertype of " + type.getQualifiedName()
                        + " does not exist, so percolate cannot see each of its members");
    }
}
