package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.Branch;
import io.github.joke.percolate.spi.BranchRenderContext;
import io.github.joke.percolate.spi.ScopeBody;
import java.util.List;
import java.util.Optional;
import javax.lang.model.SourceVersion;
import lombok.Value;
import lombok.experimental.Accessors;

// The BranchRenderContext runtime implementation: the rendered source and bodies, and the target SourceVersion.
@Value
@Accessors(fluent = true)
class BranchRenderContextImpl implements BranchRenderContext {

    CodeBlock source;
    SourceVersion sourceVersion;
    List<Branch> branches;
    Optional<ScopeBody> otherwise;
}
