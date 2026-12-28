package io.github.joke.percolate.thirdparty;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

// A binding of an annotation that percolate does not know, with a format whose reverse the row states.
@Retention(CLASS)
@Target(METHOD)
public @interface Link {

    String target();

    String source();

    String format() default "";

    // The format of the reverse direction.
    String reverseFormat() default "";

    // Why the format cannot be reversed.
    String refusal() default "";
}
