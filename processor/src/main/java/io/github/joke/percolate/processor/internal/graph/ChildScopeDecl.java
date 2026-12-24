package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.Nullability;
import javax.lang.model.type.TypeMirror;
import lombok.Value;

// What an AddOperation that maps an element needs from the scope of that element: the type and nullness of the element
// (a part of the identity of the ChildScope), and those of the result that the operation uses for each element.
@Value
public class ChildScopeDecl {
    TypeMirror elementIn;
    Nullability elementInNullness;
    TypeMirror elementOut;
    Nullability elementOutNullness;
    boolean ownerBinding;
}
