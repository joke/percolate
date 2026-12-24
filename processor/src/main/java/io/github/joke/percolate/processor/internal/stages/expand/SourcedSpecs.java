package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.graph.Value;
import io.github.joke.percolate.spi.OperationSpec;
import java.util.List;
import org.jspecify.annotations.Nullable;

// The answer of the strategies to one question: the specs for a demand with source. A binding with several sources asks
// one question for each of them, so a strategy sees exactly one.
@lombok.Value
class SourcedSpecs {

    @Nullable
    Value source;

    List<OperationSpec> specs;
}
