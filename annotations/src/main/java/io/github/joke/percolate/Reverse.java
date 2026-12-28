package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

/**
 * Says that an abstract method is the reverse of a different method of the mapper, the first method: it takes the
 * declarations of that method in the opposite direction. A candidate for the first method takes the type that this
 * method returns and returns the type that this method takes, has one parameter that is not {@link Ambient @Ambient},
 * and has no {@code @Reverse} itself.
 *
 * <p>A rename and a path are exchanged, as each {@link MapEnum @MapEnum} entry is. A {@link MapAll @MapAll} fills in
 * the other direction, but it does not copy a property that the first method filled in a different way. A declaration
 * of this method wins over the derived one for the same target. What cannot be reversed, such as a
 * {@link Map#using()}, is a compile error until this method declares it itself.
 *
 * <p>A round trip is not proved: a value can be lost without a message, for example in a {@code List} that goes into a
 * {@code Set}.
 *
 * <pre>{@code
 * @Map(target = "surname", source = "person.lastName")
 * PersonDto toDto(Person person);
 *
 * @Reverse
 * Person fromDto(PersonDto dto);
 * }</pre>
 */
@Documented
@Target(METHOD)
@Retention(CLASS)
public @interface Reverse {

    /**
     * The name of the first method. Without it, or if it is empty, exactly one method must be a candidate.
     */
    String value() default "";
}
