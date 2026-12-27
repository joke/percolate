package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

/** The container of a repeated {@link Ignore @Ignore}. */
@Documented
@Target(METHOD)
@Retention(CLASS)
public @interface IgnoreList {

    /** The annotations. */
    Ignore[] value();
}
