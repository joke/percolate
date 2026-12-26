package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

/**
 * Names the properties of a target that the generated method does not set, so the default of the class stays.
 *
 * <p>Each property of a target needs a {@link Map @Map} or a place in this list. Only a property that the class can be
 * built without can stand here: a parameter of a constructor cannot.
 */
@Documented
@Target(METHOD)
@Retention(CLASS)
public @interface Unset {

    /** The paths of the properties in the target, such as {@code "version"} or {@code "address.city"}. */
    String[] value();
}
