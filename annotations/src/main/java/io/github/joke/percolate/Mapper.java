package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.CLASS;

@Documented
@Target(TYPE)
@Retention(CLASS)
public @interface Mapper {

    /**
     * The types whose accessible instance methods the mapper can call to convert values: other mappers, or
     * handwritten classes. The generated class gets one constructor parameter for each of them.
     *
     * @return the used types, in the order of precedence
     */
    Class<?>[] uses() default {};
}
