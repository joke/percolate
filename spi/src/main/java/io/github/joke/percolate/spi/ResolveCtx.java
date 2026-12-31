package io.github.joke.percolate.spi;

import java.util.List;
import java.util.Optional;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.PrimitiveType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.spi.Container.ARRAY;
import static javax.lang.model.type.TypeKind.DECLARED;
import static javax.lang.model.type.TypeKind.TYPEVAR;

/**
 * The narrow, mockable type-query seam (change {@code type-query-seam}): the engine and strategies ask their type and
 * member questions here and treat every {@link TypeMirror}/{@link Element}/{@link TypeElement} as an opaque
 * pass-through token they never interrogate directly. The seam methods are declared as defaults over
 * {@link #types()}/{@link #elements()} so real-javac implementations (production and the test harness alike) get them
 * for free; {@code types()}/{@code elements()} themselves are removed once the last caller of them migrates (Phases
 * 4-5), leaving these the sole type/member surface.
 */
public interface ResolveCtx extends MemberQuestions, ExtensionQuestions {
    Types types();

    Elements elements();

    CallableMethods callableMethods();

    /**
     * The raw value declared for the {@code -A}-supplied processor option {@code key}, else empty when the option is
     * unset. This is the <b>only</b> processor-option accessor on the seam: a strategy reads its own option by full
     * {@code percolate.*} key and parses the raw value itself, so adding a feature that consumes an option never
     * widens this interface. The engine reads no option through here and makes no code-generation or selection
     * choice from one.
     */
    Optional<String> option(String key);

    /**
     * {@code use} as the use of its supertype {@code supertype}, with the nullness of each type argument:
     * {@code ArrayList<@Nullable A>} is a {@code List<@Nullable A>}. Empty if it is no subtype.
     */
    Optional<TypeUse> asSuper(TypeUse use, TypeElement supertype);

    /**
     * The form that describes the text of {@code type}, or empty. If more than one form is for the type, percolate
     * refuses the mapping itself and names them, and this method does not return.
     */
    Optional<TextForm> textForm(TypeMirror type);

    /** Whether {@code type} is {@code container} itself. */
    default boolean isContainer(final TypeMirror type, final Container container) {
        final var name = container.typeName();
        return ARRAY.equals(name) ? isArray(type) : isType(type, name);
    }

    // ---- type algebra --------------------------------------------------------------------------------------

    /** Whether {@code a} and {@code b} denote the same type. */
    default boolean isSameType(final TypeMirror a, final TypeMirror b) {
        return types().isSameType(a, b);
    }

    /** Whether {@code a} is assignable to {@code b}. */
    default boolean isAssignableType(final TypeMirror a, final TypeMirror b) {
        return types().isAssignable(a, b);
    }

    /** The erasure of {@code type}. */
    default TypeMirror erasure(final TypeMirror type) {
        return types().erasure(type);
    }

    /** The raw {@link TypeKind} of {@code type} — an escape hatch for lattice/table-keyed code (e.g. widening). */
    default TypeKind kind(final TypeMirror type) {
        return type.getKind();
    }

    /** Whether {@code type} is a primitive. */
    default boolean isPrimitive(final TypeMirror type) {
        return type.getKind().isPrimitive();
    }

    /** Whether {@code type} is an array. */
    default boolean isArray(final TypeMirror type) {
        return type instanceof ArrayType;
    }

    /** Whether {@code type} is a declared (class/interface) type. */
    default boolean isDeclared(final TypeMirror type) {
        return type.getKind() == DECLARED;
    }

    /** The declared type {@code element<args…>}. */
    default TypeMirror declaredType(final TypeElement element, final TypeMirror... args) {
        return types().getDeclaredType(element, args);
    }

    /** The boxed wrapper type of the primitive {@code primitive}. */
    default TypeMirror boxed(final TypeMirror primitive) {
        return types().boxedClass((PrimitiveType) primitive).asType();
    }

    /** The unboxed primitive type of the wrapper {@code wrapper}. */
    default TypeMirror unboxed(final TypeMirror wrapper) {
        return types().unboxedType(wrapper);
    }

    /** The primitive type of kind {@code kind} (e.g. {@code TypeKind.INT}). */
    default TypeMirror primitiveType(final TypeKind kind) {
        return types().getPrimitiveType(kind);
    }

    /** A short display name for {@code type}: a declared type's simple name, else its string form. */
    default String simpleName(final TypeMirror type) {
        return asTypeElement(type)
                .map(element -> element.getSimpleName().toString())
                .orElseGet(type::toString);
    }

    /** The fully-qualified name of a declared type's element, else its string form. */
    default String qualifiedName(final TypeMirror type) {
        return asTypeElement(type)
                .map(element -> element.getQualifiedName().toString())
                .orElseGet(type::toString);
    }

    /** The backing {@link TypeElement} of a declared type, or empty for a non-declared (primitive/array/…) type. */
    default Optional<TypeElement> asTypeElement(final TypeMirror type) {
        if (!isDeclared(type)) {
            return Optional.empty();
        }
        final var element = types().asElement(type);
        return element instanceof TypeElement ? Optional.of((TypeElement) element) : Optional.empty();
    }

    /** The {@link TypeElement} named {@code fqn} (e.g. {@code java.util.List}), or {@code null} if unresolvable. */
    @Nullable
    default TypeElement typeElementNamed(final String fqn) {
        return elements().getTypeElement(fqn);
    }

    // ---- higher-level type predicates (for strategies) -------------------------------------

    /** Whether {@code type}'s erasure is {@code java.util.List}. */
    default boolean isList(final TypeMirror type) {
        return isType(type, "java.util.List");
    }

    /** Whether {@code type}'s erasure is {@code java.util.Optional}. */
    default boolean isOptional(final TypeMirror type) {
        return isType(type, "java.util.Optional");
    }

    /** Whether {@code type} is assignable to {@code java.util.Collection}. */
    default boolean isCollection(final TypeMirror type) {
        return isAssignableToNamed(type, "java.util.Collection");
    }

    /** Whether {@code type} is an {@code enum} declaration. */
    default boolean isEnum(final TypeMirror type) {
        return asTypeElement(type)
                .map(element -> element.getKind() == ElementKind.ENUM)
                .orElse(false);
    }

    /** Whether {@code element} is a reference type — i.e. usable as a generic type argument (not a primitive). */
    default boolean isReferenceType(final TypeMirror element) {
        return isDeclared(element) || isArray(element) || element.getKind() == TYPEVAR;
    }

    /** Whether {@code type}'s erasure is the type named {@code fqn} (e.g. {@code java.util.List}). */
    default boolean isType(final TypeMirror type, final String fqn) {
        if (!isDeclared(type)) {
            return false;
        }
        final var named = typeElementNamed(fqn);
        return named != null && isSameType(erasure(type), erasure(named.asType()));
    }

    default boolean isAssignableToNamed(final TypeMirror type, final String fqn) {
        if (!isDeclared(type)) {
            return false;
        }
        final var named = typeElementNamed(fqn);
        return named != null && isAssignableType(erasure(type), erasure(named.asType()));
    }

    /**
     * The direct subtypes that the sealed type {@code type} permits, in the order of their declaration. It is empty for
     * a type that is not sealed, and for a compiler that does not know sealed types.
     */
    default List<TypeMirror> permittedSubtypes(final TypeMirror type) {
        return List.of();
    }

    /** Whether the generated class can use the name of {@code type}. */
    default boolean isNameable(final TypeMirror type) {
        return true;
    }
}
