package io.github.joke.percolate.spi.method;

import java.util.List;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.type.TypeMirror;
import lombok.EqualsAndHashCode;
import lombok.Value;

/**
 * A method as a member of the type that contains it: the type variables of a generic base type are replaced by the
 * type arguments of that container. The {@link #getMethod element} stays the source of names, annotations, modifiers
 * and diagnostic positions; never read a type from it. Equality uses the element only.
 */
@Value
public class ResolvedMethod {

    ExecutableElement method;

    @EqualsAndHashCode.Exclude
    TypeMirror returnType;

    /** One type per parameter of {@link #getMethod}, in declaration order. */
    @EqualsAndHashCode.Exclude
    List<TypeMirror> parameterTypes;

    @EqualsAndHashCode.Exclude
    List<TypeMirror> thrownTypes;
}
