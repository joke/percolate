package io.github.joke.percolate.processor.internal.stages.generate.component;

import io.github.joke.percolate.lib.javapoet.ClassName;
import java.util.List;

/** A JSR-330 singleton in the {@code jakarta.inject} namespace. */
public final class JakartaComponentModel implements ComponentModel {

    @Override
    public String token() {
        return "jakarta";
    }

    @Override
    public List<ClassName> typeAnnotations() {
        return List.of(ClassName.get("jakarta.inject", "Singleton"));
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
