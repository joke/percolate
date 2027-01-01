package io.github.joke.percolate.spi.directive;

import io.github.joke.percolate.spi.Extension;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;

/**
 * A service-loaded SPI role that translates the annotations it owns into {@link DirectiveSink} calls (design D7 of
 * change {@code decouple-engine-from-strategy-semantics}), registered as each other
 * {@link Extension} is. A reader is handed each mapper method, the mapper type, and each method that
 * percolate generates or can call. It SHALL be the only party that reads a user-facing mapping annotation: the
 * {@code processor} module reads none.
 */
public interface DirectiveReader extends Extension {

    /**
     * Translates {@code method}'s annotations this reader owns into calls on {@code sink}. The method can also be one
     * with a body: percolate then reports each call as a declaration without an effect.
     */
    void readMethod(ExecutableElement method, DirectiveSink sink);

    /**
     * Translates the annotations of the type {@code mapper} that this reader owns into calls on {@code sink}. The
     * processor calls it one time for each mapper, with the type that has {@code @Mapper} only. Only a level for
     * unmapped properties can be declared there. A reader that reads no type does not implement it.
     */
    default void readMapper(TypeElement mapper, LevelSink sink) {}

    /**
     * Translates the annotations of {@code method} that this reader owns into calls on {@code sink}. The processor calls
     * it for each method that it generates or can call: an abstract method of the mapper, and a method of the mapper or
     * of a used type that the generated class can call. A {@code private} and a {@code static} method are no such
     * methods. If a mapper or a used type inherits one method from more than one supertype, the processor also calls it
     * for each of these declarations, to compare them. It calls it one time for each declaration and mapper. A reader
     * that declares nothing about a method does not implement it.
     */
    default void readCallable(ExecutableElement method, CallableSink sink) {}
}
