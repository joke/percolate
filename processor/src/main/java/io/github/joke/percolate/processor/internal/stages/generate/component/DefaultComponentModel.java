package io.github.joke.percolate.processor.internal.stages.generate.component;

import io.github.joke.percolate.lib.javapoet.ClassName;
import java.util.List;

/** Plain Java: no annotation. */
public final class DefaultComponentModel implements ComponentModel {

    @Override
    public String token() {
        return "default";
    }

    @Override
    public List<ClassName> typeAnnotations() {
        return List.of();
    }

    @Override
    public List<ClassName> constructorAnnotations() {
        return List.of();
    }

    @Override
    public boolean createsUsedTypes() {
        return true;
    }
}
