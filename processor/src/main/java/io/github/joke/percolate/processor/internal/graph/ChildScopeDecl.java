package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.TypeUse;
import lombok.Value;

// What an AddOperation that maps an element needs from the scope of that element: the type and nullness of the element
// (a part of the identity of the ChildScope), and those of the result that the operation uses for each element.
@Value
public class ChildScopeDecl {
    TypeUse elementIn;
    TypeUse elementOut;
    boolean ownerBinding;
}
