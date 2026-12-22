package io.github.joke.percolate.processor.internal.stages.generate.component;

import io.github.joke.percolate.lib.javapoet.ClassName;
import java.util.List;

/** A dependent CDI bean. An application scope needs a client proxy, which a final class does not permit. */
public final class CdiComponentModel implements ComponentModel {

    @Override
    public String token() {
        return "cdi";
    }

    @Override
    public List<ClassName> typeAnnotations() {
        return List.of(ClassName.get("jakarta.enterprise.context", "Dependent"));
    }

    @Override
    public List<ClassName> constructorAnnotations() {
        return List.of(ClassName.get("jakarta.inject", "Inject"));
    }

    @Override
    public boolean createsUsedTypes() {
        return false;
    }
}
