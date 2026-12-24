package io.github.joke.percolate.processor.nullability;

import io.github.joke.percolate.spi.TypeUse;
import javax.lang.model.element.Element;
import javax.lang.model.type.TypeMirror;

public interface NullabilityResolver {
    // The use of type at scope, with the nullness of each of its parts.
    TypeUse resolve(TypeMirror type, Element scope);
}
