package io.github.joke.percolate.processor.internal.stages.generate.component;

import io.github.joke.percolate.lib.javapoet.ClassName;
import java.util.List;

/**
 * A dependency injection framework as data: the annotations that make a generated mapper known to it. The class
 * generation applies them; a model never touches the class builder.
 */
public interface ComponentModel {

    /** The value of {@code percolate.component.model} that selects this model. */
    String token();

    /** The annotations of the generated class. */
    List<ClassName> typeAnnotations();

    /** The annotations of the generated constructor. */
    List<ClassName> constructorAnnotations();

    /** Whether the generated class creates its used types itself, because no container supplies them. */
    boolean createsUsedTypes();
}
