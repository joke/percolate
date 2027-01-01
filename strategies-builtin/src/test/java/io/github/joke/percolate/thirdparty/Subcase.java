package io.github.joke.percolate.thirdparty;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

// Branches of an annotation that percolate does not know. Each source has the target at the same place. The other
// members state what each branch becomes in a reverse.
@Retention(CLASS)
@Target(METHOD)
public @interface Subcase {

    Class<?>[] sources();

    Class<?>[] targets();

    Statement reverse() default Statement.NONE;

    // Why the branches cannot be reversed, for REFUSED.
    String reason() default "";

    enum Statement {
        NONE,
        REPLACED,
        DROPPED,
        REFUSED
    }
}
