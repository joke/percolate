package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static io.github.joke.percolate.Unmapped.Level.INHERIT;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.CLASS;

/**
 * Sets how a property is reported that is unmapped: a property of a target that nothing sets, and a property of a source
 * that nothing reads.
 *
 * <p>For each side on its own, the most exact place wins: this annotation at the method, then at the type with
 * {@code @Mapper}, then the compiler option {@code -Apercolate.unmapped.target} or
 * {@code -Apercolate.unmapped.source}. Without any of them, the level of the target is {@link Level#ERROR} and the level
 * of the source is {@link Level#IGNORE}.
 *
 * <p>An annotation at a supertype of the mapper has no effect. A method that a mapper inherits keeps its own annotation.
 *
 * <p>A property that the target cannot be created without stays an error at each level. To leave out one property, use
 * {@link Ignore @Ignore}.
 *
 * <pre>{@code
 * @Unmapped(source = Unmapped.Level.ERROR)
 * PersonDto map(Person person);
 * }</pre>
 */
@Documented
@Target({TYPE, METHOD})
@Retention(CLASS)
public @interface Unmapped {

    /** The level for a property of the target that nothing sets. */
    Level target() default INHERIT;

    /** The level for a property of a source that nothing reads. */
    Level source() default INHERIT;

    /** How an unmapped property is reported. */
    enum Level {

        /** The level of the next outer place. It is equal to a member that is not written. */
        INHERIT,

        /** The compilation fails. */
        ERROR,

        /** The mapper is generated, and the compiler gives a warning. */
        WARN,

        /** Nothing is reported. */
        IGNORE
    }
}
