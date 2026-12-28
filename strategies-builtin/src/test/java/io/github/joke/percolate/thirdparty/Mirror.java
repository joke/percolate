package io.github.joke.percolate.thirdparty;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

// Declares a reverse without the annotation of percolate.
@Retention(CLASS)
@Target(METHOD)
public @interface Mirror {}
