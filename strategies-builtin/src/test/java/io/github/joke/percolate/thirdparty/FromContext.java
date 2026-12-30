package io.github.joke.percolate.thirdparty;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.CLASS;

// An annotation for an ambient value that percolate does not know. The value is the name of the inherited value.
@Retention(CLASS)
@Target(PARAMETER)
public @interface FromContext {

    String value();
}
