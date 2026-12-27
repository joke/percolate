package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

/**
 * Supplies each open property of a target from the property of the source that has the same name. It means the same as
 * one {@link Map @Map} for each of these properties. Repeatable, so one method can fill more than one target, or one
 * target from more than one source.
 *
 * <p>A property is open if the class of the target asks for it, and no {@link Map @Map}, {@link Ignore @Ignore} or more
 * exact {@code @MapAll} names it or a part of it. The names must be equal, including their case. A property that no
 * declaration supplies stays a compile error.
 *
 * <p>If more than one {@code @MapAll} of one target can supply a property, the mapper does not compile. Neither the
 * order of the declarations nor a type decides. Only one level is filled: a nested object needs a conversion method or
 * its own {@code @MapAll}.
 *
 * <p>With {@link #over()}, the object at {@link #source()} is laid over a second one, such as a patch over the current
 * object: a property comes from {@code source} if this object has the name, else from {@code over}. Only the names
 * decide, when the mapper is compiled, so a {@code null} is a value. Each property of the object at {@code source}
 * must be read by a declaration, or {@link Ignore @Ignore} must name it.
 */
@Documented
@Target(METHOD)
@Retention(CLASS)
@Repeatable(MapAllList.class)
public @interface MapAll {

    /** The path of the object whose properties are supplied. Without it, the return value of the method. */
    String target() default "";

    /**
     * The path of the object that has the values, such as {@code "person"} or {@code "order.customer"}. Without it, the
     * only parameter that is not {@link Ambient @Ambient}.
     */
    String source() default "";

    /**
     * The path of a second object, below the one at {@link #source()}, such as {@code "current"}. It supplies each
     * property that the object at {@code source} does not have. Without it, there is no second object. The empty text
     * is an error.
     */
    String over() default "";
}
