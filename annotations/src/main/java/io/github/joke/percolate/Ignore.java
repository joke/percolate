package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

/**
 * Names properties that a mapper method leaves out on purpose. One annotation names one side only: the properties of the
 * target in {@link #target()}, or the properties and parameters of the source in {@link #source()}. Repeat the
 * annotation for both sides.
 *
 * <p>A property of the target that is named here is not set, so the default of the class stays. Only a property that the
 * class can be built without can stand here: a parameter of a constructor cannot.
 *
 * <p>A property or a parameter of the source that is named here is not reported as a value that nothing reads, see
 * {@code @Unmapped}. A path of the source starts with a parameter, as the source of a {@link Map @Map} does.
 *
 * <p>A name that is wrong is an error at each level: a property that does not exist, that a declaration uses, or that
 * percolate would not ask for.
 *
 * <pre>{@code
 * @MapAll
 * @Ignore(source = {"person.password", "person.age"})
 * @Ignore(target = "version")
 * PersonDto map(Person person);
 * }</pre>
 */
@Documented
@Repeatable(IgnoreList.class)
@Target(METHOD)
@Retention(CLASS)
public @interface Ignore {

    /** The paths of the properties in the target, such as {@code "version"} or {@code "address.city"}. */
    String[] target() default {};

    /** The paths of the properties in the source, such as {@code "person.password"}, or the names of parameters. */
    String[] source() default {};
}
