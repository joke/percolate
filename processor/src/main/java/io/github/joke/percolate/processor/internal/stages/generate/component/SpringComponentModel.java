package io.github.joke.percolate.processor.internal.stages.generate.component;

import io.github.joke.percolate.lib.javapoet.ClassName;
import java.util.List;

/** A Spring component. Spring injects through a single constructor without an annotation. */
public final class SpringComponentModel implements ComponentModel {

    @Override
    public String token() {
        return "spring";
    }

    @Override
    public List<ClassName> typeAnnotations() {
        return List.of(ClassName.get("org.springframework.stereotype", "Component"));
    }

    @Override
    public List<ClassName> constructorAnnotations() {
        return List.of();
    }

    @Override
    public boolean createsUsedTypes() {
        return false;
    }
}
