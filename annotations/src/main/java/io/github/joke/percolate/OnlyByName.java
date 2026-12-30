package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

/**
 * Marks a method that percolate never selects because of its types: not for a pair of types, not as a step of a chain
 * and not for an element. The method excludes no conversion and is no part of an ambiguity. A {@link Map#using()} with
 * its name calls it as each other method. Percolate still generates the body of an abstract method with it.
 *
 * <p>Use it on a method of the mapper or of a used type. It is read at the declaration that is called, so a method that
 * overrides it must have it too.
 */
@Documented
@Target(METHOD)
@Retention(CLASS)
public @interface OnlyByName {}
