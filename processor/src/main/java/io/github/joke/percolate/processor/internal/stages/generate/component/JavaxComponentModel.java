package io.github.joke.percolate.processor.internal.stages.generate.component;

import io.github.joke.percolate.lib.javapoet.ClassName;
import java.util.List;

/** A JSR-330 singleton in the {@code javax.inject} namespace. */
public final class JavaxComponentModel implements ComponentModel {

    @Override
    public String token() {
        return "javax";
    }

    @Override
    public List<ClassName> typeAnnotations() {
        return List.of(ClassName.get("javax.inject", "Singleton"));
    }

    @Override
    public List<ClassName> constructorAnnotations() {
        return List.of(ClassName.get("javax.inject", "Inject"));
    }

    @Override
    public boolean createsUsedTypes() {
        return false;
    }
}
