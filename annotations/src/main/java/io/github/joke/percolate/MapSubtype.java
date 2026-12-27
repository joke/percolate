package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

/**
 * Declares one branch of a mapper method: a source value of the type {@link #source()} is mapped to the type
 * {@link #target()}. Repeatable, so one method carries one {@code @MapSubtype} per branch.
 *
 * <p>The source type is a real subtype of the source of the method, and the target type is the target of the method or
 * a subtype of it. If a value can arrive that no branch covers, the method declares what happens with it: with
 * {@code @Map} or {@code @Ignore} for the parts of the target, or with a {@code @Map} for the return value itself. A
 * sealed source whose subtypes are all covered needs no such declaration.
 */
@Documented
@Target(METHOD)
@Retention(CLASS)
@Repeatable(MapSubtypeList.class)
public @interface MapSubtype {

    /** The subtype of the source that this branch applies to. */
    Class<?> source();

    /** The type that a value of {@link #source()} is mapped to. */
    Class<?> target();
}
