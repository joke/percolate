package io.github.joke.percolate.spi.type;

import java.util.List;
import java.util.Optional;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;

import static javax.lang.model.type.TypeKind.DECLARED;
import static javax.lang.model.type.TypeKind.TYPEVAR;

/**
 * The questions about types. Each question takes a {@link TypeUse}, and each answer that is a type is one.
 *
 * <p>A question with {@code Type} at its end compares only the types. {@link #fits} and {@link #isAssignable} also
 * compare the nullness of each part.
 */
public interface TypeQuestions {

    /**
     * The use of {@code type} with the nullness of each of its parts, read at {@code declaration}: the method whose
     * result it is, the parameter or field that has it, or the class that contains it. This is the only place where a
     * strategy gets a nullness that it does not declare itself.
     */
    TypeUse typeUse(TypeMirror type, Element declaration);

    /**
     * The type with the qualified name {@code name} and the type arguments {@code arguments}, never {@code null}. It is
     * empty if the compiler does not know the name. Without arguments it is the raw type of a generic class.
     *
     * @throws IllegalArgumentException if the number of arguments is wrong for the class
     */
    Optional<TypeUse> typeNamed(String name, TypeUse... arguments);

    /**
     * The class of {@code type}, which is a declared type, with the type arguments {@code arguments}. It keeps the
     * nullness.
     */
    TypeUse withArguments(TypeUse type, TypeUse... arguments);

    /**
     * Whether {@code value} can be used where {@code demanded} is needed. Both the type and the nullness must fit. A
     * subtype fits its supertype, and a primitive type fits only itself. The nullness of each type argument and of the
     * component of an array must be equal, because the receiver can also add an element.
     */
    boolean fits(TypeUse value, TypeUse demanded);

    /**
     * Like {@link #fits}, but for the result or the argument of a call: it also accepts what Java converts there, such
     * as an {@code int} for an {@code Integer}.
     */
    boolean isAssignable(TypeUse value, TypeUse demanded);

    /** Whether {@code a} and {@code b} denote the same type, without regard to the nullness. */
    boolean isSameType(TypeUse a, TypeUse b);

    /** Whether Java can assign a value of the type of {@code a} to {@code b}, without regard to the nullness. */
    boolean isAssignableType(TypeUse a, TypeUse b);

    /**
     * {@code use} as the use of its supertype with the qualified name {@code name}, with the nullness of each type
     * argument: {@code ArrayList<@Nullable A>} is a {@code java.util.List<@Nullable A>}. Empty if it is no subtype.
     */
    Optional<TypeUse> asSuper(TypeUse use, String name);

    /** The erasure of {@code type}: it has the same nullness and no parts. */
    TypeUse erasure(TypeUse type);

    /** The primitive type of kind {@code kind}, such as {@code TypeKind.INT}. */
    TypeUse primitiveType(TypeKind kind);

    /** The wrapper type of the primitive type {@code primitive}. */
    TypeUse boxed(TypeUse primitive);

    /** The primitive type of the wrapper type {@code wrapper}. */
    TypeUse unboxed(TypeUse wrapper);

    /**
     * The direct subtypes that the sealed type {@code type} permits, in the order of their declaration. It is empty for
     * a type that is not sealed, and for a compiler that does not know sealed types.
     */
    List<TypeUse> permittedSubtypes(TypeUse type);

    /** Whether the generated class can use the name of {@code type}. */
    boolean isNameable(TypeUse type);

    /** The raw {@link TypeKind} of {@code type}, for code that reads a table by kind. */
    default TypeKind kind(final TypeUse type) {
        return type.getType().getKind();
    }

    /** Whether {@code type} is a primitive. */
    default boolean isPrimitive(final TypeUse type) {
        return type.getType().getKind().isPrimitive();
    }

    /** Whether {@code type} is an array. */
    default boolean isArray(final TypeUse type) {
        return type.getType() instanceof ArrayType;
    }

    /** Whether {@code type} is a declared (class or interface) type. */
    default boolean isDeclared(final TypeUse type) {
        return type.getType().getKind() == DECLARED;
    }

    /** Whether {@code type} can be a type argument: it is no primitive. */
    default boolean isReferenceType(final TypeUse type) {
        return isDeclared(type) || isArray(type) || type.getType().getKind() == TYPEVAR;
    }

    /** The class of a declared type, or empty for each other type. */
    default Optional<TypeElement> asTypeElement(final TypeUse type) {
        if (!isDeclared(type)) {
            return Optional.empty();
        }
        final var element = ((DeclaredType) type.getType()).asElement();
        return element instanceof TypeElement ? Optional.of((TypeElement) element) : Optional.empty();
    }

    /** The simple name of a declared type, else its text. */
    default String simpleName(final TypeUse type) {
        return asTypeElement(type)
                .map(element -> element.getSimpleName().toString())
                .orElseGet(() -> type.getType().toString());
    }

    /** The qualified name of a declared type, else its text. */
    default String qualifiedName(final TypeUse type) {
        return asTypeElement(type)
                .map(element -> element.getQualifiedName().toString())
                .orElseGet(() -> type.getType().toString());
    }

    /** Whether {@code type} is an {@code enum}. */
    default boolean isEnum(final TypeUse type) {
        return asTypeElement(type)
                .map(element -> element.getKind() == ElementKind.ENUM)
                .orElse(false);
    }

    /** Whether the erasure of {@code type} is the type with the qualified name {@code name}. */
    default boolean isType(final TypeUse type, final String name) {
        return isDeclared(type)
                && typeNamed(name)
                        .filter(named -> isSameType(erasure(type), erasure(named)))
                        .isPresent();
    }

    /** Whether the erasure of {@code type} is assignable to the type with the qualified name {@code name}. */
    default boolean isAssignableToNamed(final TypeUse type, final String name) {
        return isDeclared(type)
                && typeNamed(name)
                        .filter(named -> isAssignableType(erasure(type), erasure(named)))
                        .isPresent();
    }
}
