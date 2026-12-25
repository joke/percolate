package io.github.joke.percolate.spi;

import lombok.Value;

/** One way to read a segment of a source path from its parent. */
@Value
public class Read {

    String label;
    int weight;
    OperationCodegen codegen;
    TypeUse result;
}
