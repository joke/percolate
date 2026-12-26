package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

/** The container of the repeated {@link MapAll} annotations of one method. */
@Documented
@Target(METHOD)
@Retention(CLASS)
public @interface MapAllList {

    /** The declarations in their order. */
    MapAll[] value();
}
