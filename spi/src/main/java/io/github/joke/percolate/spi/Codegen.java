package io.github.joke.percolate.spi;

/**
 * Marker for the code of a {@link Rule}: an {@link OperationCodegen} renders an expression from the values of the
 * premises, a {@link BodyCodegen} renders the statements of a method body, a {@link ScopeCodegen} renders a call with a
 * lambda, an {@link EntryCodegen} renders a step that converts a key and a value, and a {@link BranchCodegen} renders
 * the selection of one of several bodies. The snippets of a container are wrapped into {@link OperationCodegen}s by the
 * {@link Container} base.
 */
public interface Codegen {}
