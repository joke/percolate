package io.github.joke.percolate.spi;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.PrimitiveType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import org.jspecify.annotations.Nullable;

import static java.util.stream.Collectors.toUnmodifiableList;
import static javax.lang.model.type.TypeKind.ARRAY;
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
public interface ResolveCtx {
    Types types();

    Elements elements();

    @Nullable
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
     * The use of {@code type} with the nullness of each of its parts, read at {@code declaration}: the method whose
     * result it is, the parameter or field that has it, or the class that contains it. This is the only place where a
     * strategy gets a nullness that it does not declare itself.
     */
    TypeUse typeUse(TypeMirror type, Element declaration);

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

    /**
     * {@code use} as the use of its supertype {@code supertype}, with the nullness of each type argument:
     * {@code ArrayList<@Nullable A>} is a {@code List<@Nullable A>}. Empty if it is no subtype.
     */
    Optional<TypeUse> asSuper(TypeUse use, TypeElement supertype);

    /** Each {@link Sequence} and {@link Presence} on the processor path. */
    List<Container> containers();

    /** Each {@link TextForm} on the processor path. */
    List<TextForm> textForms();

    /** The forms that describe the text of {@code type}. More than one is an error of the processor path. */
    default List<TextForm> textFormsOf(final TypeMirror type) {
        return textForms().stream().filter(form -> form.matches(type, this)).collect(toUnmodifiableList());
    }

    /** {@code use} as the container that it is itself, or empty. */
    default Optional<ContainerView> containerOf(final TypeUse use) {
        if (use.getArguments().isEmpty()) {
            return Optional.empty();
        }
        return containers().stream()
                .filter(container -> isContainer(use.getType(), container))
                .findFirst()
                .map(container -> new ContainerView(container, use));
    }

    /** {@code use} as the container that it is or extends: a class that implements {@code List<A>} is one. */
    default Optional<ContainerView> viewOf(final TypeUse use) {
        return containerOf(use).or(() -> containers().stream()
                .flatMap(container -> declarationOf(container)
                        .flatMap(erasure -> asSuper(use, erasure))
                        .filter(supertype -> !supertype.getArguments().isEmpty())
                        .map(supertype -> new ContainerView(container, supertype))
                        .stream())
                .findFirst());
    }

    /** Whether {@code type} is {@code container} itself. */
    default boolean isContainer(final TypeMirror type, final Container container) {
        final var name = container.typeName();
        return Container.ARRAY.equals(name) ? isArray(type) : isType(type, name);
    }

    /** The declaration of the type of {@code container}, or empty for arrays and for a type that is not there. */
    default Optional<TypeElement> declarationOf(final Container container) {
        final var name = container.typeName();
        return Container.ARRAY.equals(name) ? Optional.empty() : Optional.ofNullable(typeElementNamed(name));
    }

    // ---- type algebra --------------------------------------------------------------------------------------

    /** Whether {@code a} and {@code b} denote the same type. */
    default boolean isSameType(final TypeMirror a, final TypeMirror b) {
        return types().isSameType(a, b);
    }

    /** Whether {@code a} is assignable to {@code b}. */
    default boolean isAssignable(final TypeMirror a, final TypeMirror b) {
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
        return type.getKind() == ARRAY;
    }

    /** Whether {@code type} is a declared (class/interface) type. */
    default boolean isDeclared(final TypeMirror type) {
        return type.getKind() == DECLARED;
    }

    /** The {@code index}-th type argument of the declared type {@code type}. */
    default TypeMirror typeArgument(final TypeMirror type, final int index) {
        if (!isDeclared(type)) {
            throw new IllegalArgumentException("Not a declared type: " + type);
        }
        final var args = ((DeclaredType) type).getTypeArguments();
        if (index < 0 || index >= args.size()) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for type arguments of " + type);
        }
        return args.get(index);
    }

    /** The declared type {@code element<args…>}. */
    default TypeMirror declaredType(final TypeElement element, final TypeMirror... args) {
        return types().getDeclaredType(element, args);
    }

    /** The array type over {@code component}. */
    default TypeMirror arrayType(final TypeMirror component) {
        return types().getArrayType(component);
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

    /** Whether {@code type}'s erasure is {@code java.util.Set}. */
    default boolean isSet(final TypeMirror type) {
        return isType(type, "java.util.Set");
    }

    /** Whether {@code type}'s erasure is {@code java.util.Optional}. */
    default boolean isOptional(final TypeMirror type) {
        return isType(type, "java.util.Optional");
    }

    /** Whether {@code type}'s erasure is {@code java.util.stream.Stream}. */
    default boolean isStream(final TypeMirror type) {
        return isType(type, "java.util.stream.Stream");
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
        return named != null && isAssignable(erasure(type), erasure(named.asType()));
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

    // ---- members ---------------------------------------------------------------------------------------------

    /**
     * The members of {@code type} that the generated code can use, with the types of this use: its own and the
     * inherited ones, without those of {@code java.lang.Object}. A member is left out if the generated class cannot
     * access it or its class, or if it declares a checked exception. The constructors of a class that cannot be created
     * are left out, too. A type that is no class or interface has no members.
     */
    Stream<Member> members(TypeUse type);

    /**
     * Each member of {@code type}, also the ones that the generated code cannot use and the fields of its
     * superclasses that it does not inherit. It answers questions about the data that a class holds. Never write code that uses such a member.
     */
    Stream<Member> everyMember(TypeUse type);
}
