package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.EntryRenderContext;
import io.github.joke.percolate.spi.ScopeBody;
import lombok.Value;
import lombok.experimental.Accessors;

// The EntryRenderContext runtime implementation: the rendered source and bodies, and the names of the variables.
@Value
@Accessors(fluent = true)
class EntryRenderContextImpl implements EntryRenderContext {

    CodeBlock source;
    String entry;
    String result;
    ScopeBody key;
    ScopeBody value;
}
