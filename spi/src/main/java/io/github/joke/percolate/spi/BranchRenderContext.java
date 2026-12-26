package io.github.joke.percolate.spi;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import java.util.List;
import java.util.Optional;
import javax.lang.model.SourceVersion;

/** What a {@link BranchCodegen} renders against. */
public interface BranchRenderContext {

    /** The value that the branches read. It is a variable or a parameter, so reading it twice evaluates nothing twice. */
    CodeBlock source();

    /** The target {@link SourceVersion} the generated code must compile against. */
    SourceVersion sourceVersion();

    /** The branches, in the order of the premises of the rule. */
    List<Branch> branches();

    /** The body for a value without a branch, or empty if the rule has no premise for it. */
    Optional<BranchBody> otherwise();
}
