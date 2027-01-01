package io.github.joke.percolate.spi.type;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.container.ContainerView;
import io.github.joke.percolate.spi.container.Presence;
import java.util.List;
import java.util.stream.Stream;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.PrimitiveType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.TypeVariable;
import javax.lang.model.type.WildcardType;
import lombok.EqualsAndHashCode;
import lombok.Value;
import lombok.With;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE;
import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.type.Nullability.NULLABLE;
import static java.lang.Math.min;
import static java.util.Locale.ROOT;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;
import static javax.lang.model.element.ElementKind.INTERFACE;
import static javax.lang.model.type.TypeKind.ARRAY;
import static javax.lang.model.type.TypeKind.DECLARED;
import static javax.lang.model.type.TypeKind.WILDCARD;

/**
 * The use of a type: the type of the compiler, its nullness, and the same value for each part of it. It is the only
 * description of a type in the SPI, so a type and its nullness are never two values. {@code List<@Nullable String>} in
 * null-marked code is a {@code NON_NULL} list with one {@code NULLABLE} argument.
 *
 * <p>The parts are the type arguments of a declared type, the component of an array, or the bound of a wildcard. A raw
 * type, a primitive type and an unbounded wildcard have no parts.
 *
 * <p>A strategy gets a type use from {@link ResolveCtx}: {@link ResolveCtx#typeUse} reads a type at its declaration,
 * {@link ResolveCtx#typeNamed} finds a class by its name, and {@link ResolveCtx#withArguments} puts other type
 * arguments on a class. Each question about the type goes to {@link ResolveCtx} with the type use itself, so a strategy
 * does not need {@link #getType} for a question. {@link #nonNull} and {@link #nullable} make a type use from a type of
 * the compiler, with the parts that the caller already has.
 *
 * <p>Each part also says if it can be changed, see {@link Modifiability}. A strategy that creates a collection reads it
 * from the use, and never from an annotation.
 *
 * <p>Two type uses are equal if their types have the same name and the nullness of each part is equal. An annotation and
 * the mark of a class thus have the same meaning. Equality ignores the {@link Modifiability}, so it selects no method.
 */
@Value
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class TypeUse {
    TypeMirror type;

    @With
    Nullability nullness;

    List<TypeUse> arguments;

    @With
    Modifiability modifiability;

    /** A use that can be changed. */
    public TypeUse(final TypeMirror type, final Nullability nullness, final List<TypeUse> arguments) {
        this(type, nullness, arguments, MODIFIABLE);
    }

    public TypeUse(
            final TypeMirror type,
            final Nullability nullness,
            final List<TypeUse> arguments,
            final Modifiability modifiability) {
        this.type = type;
        this.nullness = nullness;
        this.arguments = List.copyOf(arguments);
        this.modifiability = modifiability;
    }

    /** A use of {@code type} that is never {@code null}, with its parts. */
    public static TypeUse nonNull(final TypeMirror type, final TypeUse... arguments) {
        return new TypeUse(type, NON_NULL, List.of(arguments));
    }

    /** A use of {@code type} that can be {@code null}, with its parts. */
    public static TypeUse nullable(final TypeMirror type, final TypeUse... arguments) {
        return new TypeUse(type, NULLABLE, List.of(arguments));
    }

    /** The {@code index}-th type argument, or the component of an array with the index 0. */
    public TypeUse argument(final int index) {
        return arguments.get(index);
    }

    public boolean isNullable() {
        return nullness == NULLABLE;
    }

    /** Whether the value refuses each change, as a view does, too. */
    public boolean isUnmodifiable() {
        return modifiability != MODIFIABLE;
    }

    /**
     * Whether no part needs a mapping of its own to get the mark of the same part of {@code target}, at each depth. The
     * mark of the type itself does not count. The part of a wildcard is its bound. The mark of an array, and of a class
     * without type arguments, does not count, because no code can wrap such a value.
     */
    public boolean partsAgree(final TypeUse target) {
        return range(0, min(arguments.size(), target.arguments.size())).allMatch(index -> argument(index)
                .bound()
                .agreesWith(target.argument(index).bound()));
    }

    // Whether this part needs no mapping of its own for the part target.
    @VisibleForTesting
    boolean agreesWith(final TypeUse target) {
        return (!target.takesMark() || modifiability.agreesWith(target.modifiability)) && partsAgree(target);
    }

    // What the part of a wildcard holds: its bound.
    @VisibleForTesting
    TypeUse bound() {
        return type.getKind() == WILDCARD && !arguments.isEmpty() ? argument(0) : this;
    }

    // Whether a value of this type can have a wrapper: not an array, and not a class without type arguments, such as
    // a bean or a text. A container of another library can be a class with type arguments, so such a class counts.
    @VisibleForTesting
    boolean takesMark() {
        if (type.getKind() != DECLARED) {
            return type.getKind() != ARRAY;
        }
        final var declared = (DeclaredType) type;
        return declared.asElement().getKind() == INTERFACE
                || !declared.getTypeArguments().isEmpty();
    }

    /** The mark of the type and of each part, the parts of a type after the type itself. */
    public List<Modifiability> modifiabilities() {
        return concat(Stream.of(modifiability), arguments.stream().flatMap(part -> part.modifiabilities().stream()))
                .collect(toUnmodifiableList());
    }

    /** Whether the value can be {@code null}, or is a {@link Presence} type that can be empty. */
    public boolean canBeAbsent(final ResolveCtx ctx) {
        return isNullable()
                || ctx.containerOf(this).filter(ContainerView::isPresence).isPresent();
    }

    /**
     * The name and the nullness of each part, for example {@code java.util.List!<java.lang.String?>}. It contains no
     * annotation. The engine uses it as a part of the identity of a value, and it is not text for an error.
     */
    @Override
    @EqualsAndHashCode.Include
    public String toString() {
        return arguments.isEmpty() ? leafName() + mark() : composedName();
    }

    /**
     * The type as an author writes it in null-marked code, for the text of an error:
     * {@code java.util.List<@Nullable java.lang.String>}.
     */
    public String text() {
        if (type instanceof ArrayType) {
            return arrayText();
        }
        return type instanceof WildcardType ? wildcardText((WildcardType) type) : annotation() + plainText();
    }

    @VisibleForTesting
    String arrayText() {
        return argument(0).text() + (isNullable() ? " @Nullable []" : "[]");
    }

    @VisibleForTesting
    String annotation() {
        return isNullable() ? "@Nullable " : "";
    }

    /** The text of a type that is no array and no wildcard, without its own nullness. */
    @VisibleForTesting
    String plainText() {
        return arguments.isEmpty()
                ? leafName()
                : declaredName() + arguments.stream().map(TypeUse::text).collect(joining(", ", "<", ">"));
    }

    /** A wildcard has only the nullness of its bound. */
    @VisibleForTesting
    String wildcardText(final WildcardType wildcard) {
        return arguments.isEmpty()
                ? "?"
                : wildcardPrefix(wildcard) + argument(0).text();
    }

    /** The name of a type with parts. */
    @VisibleForTesting
    String composedName() {
        if (type instanceof ArrayType) {
            return argument(0) + "[]" + mark();
        }
        return type instanceof WildcardType
                ? wildcardPrefix((WildcardType) type) + argument(0) + mark()
                : declaredName()
                        + mark()
                        + arguments.stream().map(TypeUse::toString).collect(joining(",", "<", ">"));
    }

    @VisibleForTesting
    String wildcardPrefix(final WildcardType wildcard) {
        return wildcard.getExtendsBound() == null ? "? super " : "? extends ";
    }

    @VisibleForTesting
    String mark() {
        return isNullable() ? "?" : "!";
    }

    /**
     * The name of a type without parts. The text of a compiler type contains its annotations, so it is only used for a
     * type that has no other name.
     */
    @VisibleForTesting
    String leafName() {
        if (type instanceof PrimitiveType) {
            return type.getKind().name().toLowerCase(ROOT);
        }
        return type instanceof DeclaredType ? declaredLeafName((DeclaredType) type) : otherName();
    }

    /** The text of the type keeps the type arguments of a use that was built without its parts. */
    @VisibleForTesting
    String declaredLeafName(final DeclaredType declared) {
        return declared.getTypeArguments().isEmpty() ? declaredName() : declared.toString();
    }

    @VisibleForTesting
    String otherName() {
        return type instanceof TypeVariable && !type.getAnnotationMirrors().isEmpty()
                ? ((TypeVariable) type).asElement().toString()
                : type.toString();
    }

    /** The name of the class, after the enclosing type if that one has type arguments of its own. */
    @VisibleForTesting
    String declaredName() {
        if (!(type instanceof DeclaredType)) {
            return type.toString();
        }
        final var declared = (DeclaredType) type;
        return Stream.of(declared.getEnclosingType())
                        .filter(DeclaredType.class::isInstance)
                        .filter(enclosing ->
                                !((DeclaredType) enclosing).getTypeArguments().isEmpty())
                        .map(enclosing -> enclosing + ".")
                        .collect(joining())
                + declared.asElement();
    }
}
