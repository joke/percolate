package io.github.joke.percolate.thirdparty;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

// An annotation that hides a method, which percolate does not know.
@Retention(CLASS)
@Target(METHOD)
public @interface Unlisted {}
