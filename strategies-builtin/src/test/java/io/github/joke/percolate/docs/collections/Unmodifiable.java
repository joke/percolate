package io.github.joke.percolate.docs.collections;

import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

// tag::annotation[]
@Target({ElementType.TYPE_USE, ElementType.METHOD})
public @interface Unmodifiable {}
// end::annotation[]
