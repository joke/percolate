package io.github.joke.percolate.spi.directive;

import javax.lang.model.element.VariableElement;

/**
 * What a {@link DirectiveReader} declares about one method that percolate generates or can call. These are facts about
 * the method, and not about a mapping.
 */
public interface CallableSink {

    /**
     * Publishes {@code parameter} as a named scope input with the declared {@code visibility}. A parameter with the
     * visibility {@link Visibility#INHERITED} of a method that percolate calls takes the inherited value with this name.
     */
    void scopeInput(VariableElement parameter, String name, Visibility visibility);

    /**
     * Declares that percolate never selects the method because of its types. Only a mapping that names the method calls
     * it (see {@link DirectiveSink#using}).
     */
    void onlyByName();
}
