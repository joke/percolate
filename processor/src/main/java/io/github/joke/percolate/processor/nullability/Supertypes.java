package io.github.joke.percolate.processor.nullability;

import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.TypeParameterElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.Math.min;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableMap;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;

// Describes the use of a type as the use of one of its supertypes: ArrayList<@Nullable A> as List<@Nullable A> (design
// D4 of change element-nullness). The compiler has the supertypes of a type, but without the annotations of their type
// arguments. So the types come from the compiler, and the nullness from the declaration of the supertype: the nullness
// of a type variable is the one of the type argument that replaces it, and the class that has the extends clause says
// the nullness of all other parts.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class Supertypes {

    private final Types types;
    private final NullabilityResolver resolver;

    // Empty if type is no subtype of supertype. A raw type gives a supertype without type arguments.
    public Optional<TypeUse> asSuper(final TypeUse use, final TypeElement supertype) {
        if (!types.isSubtype(types.erasure(use.getType()), types.erasure(supertype.asType()))) {
            return Optional.empty();
        }
        return search(use, supertype);
    }

    @VisibleForTesting
    Optional<TypeUse> search(final TypeUse use, final TypeElement supertype) {
        if (supertype.equals(types.asElement(use.getType()))) {
            return Optional.of(use);
        }
        return directSupertypes(use)
                .map(direct -> search(direct, supertype))
                .flatMap(Optional::stream)
                .findFirst();
    }

    @VisibleForTesting
    Stream<TypeUse> directSupertypes(final TypeUse use) {
        final var element = types.asElement(use.getType());
        return types.directSupertypes(use.getType()).stream().map(direct -> supertype(use, element, direct));
    }

    // actual is the direct supertype of use, as the compiler gives it.
    @VisibleForTesting
    TypeUse supertype(final TypeUse use, final Element element, final TypeMirror actual) {
        final var unannotated = resolver.resolve(actual, element);
        final var declared = declaredSupertypes(element)
                .filter(type -> types.asElement(actual).equals(types.asElement(type)))
                .map(type -> resolver.resolve(type, element))
                .findFirst()
                .orElse(unannotated);
        return substitute(declared, unannotated, argumentsOf(use, element))
                .withNullness(use.getNullness())
                .withModifiability(use.getModifiability());
    }

    // The supertypes that the extends and the implements clause of a class have, or the bounds of a type variable.
    @VisibleForTesting
    Stream<? extends TypeMirror> declaredSupertypes(final Element element) {
        if (element instanceof TypeParameterElement) {
            return ((TypeParameterElement) element).getBounds().stream();
        }
        final var type = (TypeElement) element;
        return concat(Stream.of(type.getSuperclass()), type.getInterfaces().stream());
    }

    // The type argument for each type variable of the class. A raw type has none.
    @VisibleForTesting
    Map<Element, TypeUse> argumentsOf(final TypeUse use, final Element element) {
        if (!(element instanceof TypeElement)) {
            return Map.of();
        }
        final var parameters = ((TypeElement) element).getTypeParameters();
        return range(0, min(parameters.size(), use.getArguments().size()))
                .boxed()
                .collect(toUnmodifiableMap(parameters::get, use::argument));
    }

    // declared and actual are the same type; only actual has the type arguments instead of the type variables.
    public TypeUse substitute(final TypeUse declared, final TypeUse actual, final Map<Element, TypeUse> arguments) {
        return Optional.ofNullable(types.asElement(declared.getType()))
                .map(arguments::get)
                .map(argument -> annotated(argument, declared))
                .orElseGet(() -> new TypeUse(
                        actual.getType(),
                        declared.getNullness(),
                        parts(declared, actual, arguments),
                        declared.getModifiability()));
    }

    // An annotation of the type variable wins over the type argument. A mark of the member that declares the variable
    // counts too, so it is read from the use.
    @VisibleForTesting
    TypeUse annotated(final TypeUse argument, final TypeUse variable) {
        final var declaredMark = variable.isUnmodifiable() ? variable.getModifiability() : argument.getModifiability();
        return argument.withNullness(
                        resolver.annotatedNullness(variable.getType()).orElse(argument.getNullness()))
                .withModifiability(
                        resolver.annotatedModifiability(variable.getType()).orElse(declaredMark));
    }

    @VisibleForTesting
    List<TypeUse> parts(final TypeUse declared, final TypeUse actual, final Map<Element, TypeUse> arguments) {
        return range(
                        0,
                        min(
                                declared.getArguments().size(),
                                actual.getArguments().size()))
                .mapToObj(index -> substitute(declared.argument(index), actual.argument(index), arguments))
                .collect(toUnmodifiableList());
    }
}
