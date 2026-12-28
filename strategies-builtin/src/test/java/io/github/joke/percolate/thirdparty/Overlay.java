package io.github.joke.percolate.thirdparty;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

// An annotation that percolate does not know. OverlayDirectiveReader translates it, for the specs of the sink.
@Retention(CLASS)
@Target(METHOD)
public @interface Overlay {

    String patch();

    String base() default "";
}
