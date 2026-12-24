package io.github.joke.percolate;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.TYPE_USE;
import static java.lang.annotation.RetentionPolicy.CLASS;

/**
 * Shows percolate if the compiler reads the type annotations of compiled classes. Some versions of the JDK hide them.
 * This type is not for use in applications.
 */
public interface TypeAnnotationProbe {

    /**
     * The result type has a type annotation. If percolate does not see it in this compiled class, the compiler hides
     * type annotations.
     *
     * @return nothing of interest, because nothing calls this method
     */
    @Marker
    String probe();

    /** The type annotation that percolate looks for. */
    @Documented
    @Target(TYPE_USE)
    @Retention(CLASS)
    @interface Marker {}
}
