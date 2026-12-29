package io.github.joke.percolate.spi.builtins.roles;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

/** Test-only annotation: the target gets the text that the table of {@link CodeTableFixture} has for the key. */
@Retention(CLASS)
@Target(METHOD)
public @interface Code {

    String target();

    String key();
}
