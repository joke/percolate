package io.github.joke.percolate.processor.nullability;

import io.github.joke.percolate.spi.Modifiability;
import io.github.joke.percolate.spi.Nullability;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Optional;
import javax.lang.model.element.Element;
import javax.lang.model.type.TypeMirror;

public interface NullabilityResolver {
    // The use of type at scope, with the nullness of each of its parts.
    TypeUse resolve(TypeMirror type, Element scope);

    // The nullness that an annotation of type itself says, without the marks and the default.
    Optional<Nullability> annotatedNullness(TypeMirror type);

    // The mark for modifiability that an annotation of type itself says.
    Optional<Modifiability> annotatedModifiability(TypeMirror type);
}
