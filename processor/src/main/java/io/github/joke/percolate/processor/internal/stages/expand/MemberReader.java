package io.github.joke.percolate.processor.internal.stages.expand;

import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.processor.nullability.Supertypes;
import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.ExecutableType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.TypeVariable;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableMap;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;
import static javax.lang.model.element.ElementKind.CONSTRUCTOR;
import static javax.lang.model.element.ElementKind.ENUM_CONSTANT;
import static javax.lang.model.element.ElementKind.FIELD;
import static javax.lang.model.element.ElementKind.METHOD;
import static javax.lang.model.element.Modifier.PRIVATE;
import static javax.lang.model.type.TypeKind.TYPEVAR;

// Reads the members of one use of a class, with the type arguments of the use in place of the type variables (design D1
// of change accessible-members). The compiler substitutes the types but drops the annotations of the type arguments, so
// the nullness comes from the declaration, as for supertypes. The thin javax.lang.model leaf of the member queries,
// covered end-to-end by the compile-based layer.
@CoverageIgnore
@RequiredArgsConstructor
class MemberReader {

    private static final String OBJECT = "java.lang.Object";
    private static final Set<ElementKind> READABLE = Set.of(CONSTRUCTOR, METHOD, FIELD, ENUM_CONSTANT);

    private final Elements elements;
    private final Types types;
    private final NullabilityResolver resolver;
    private final Supertypes supertypes;

    // The members of the class that wanted accepts, without those of java.lang.Object.
    @VisibleForTesting
    Stream<Member> members(final TypeUse use, final TypeElement type, final Predicate<Element> wanted) {
        return read(use, type, elements.getAllMembers(type).stream().filter(wanted));
    }

    // As members, and the private fields of the superclasses, which Java does not count as members.
    @VisibleForTesting
    Stream<Member> everyMember(final TypeUse use, final TypeElement type) {
        return read(use, type, concat(elements.getAllMembers(type).stream(), hiddenFields(type)));
    }

    @VisibleForTesting
    Stream<? extends Element> hiddenFields(final TypeElement type) {
        return superclassOf(type).stream()
                .flatMap(parent -> concat(
                        parent.getEnclosedElements().stream()
                                .filter(member -> member.getKind() == FIELD
                                        && member.getModifiers().contains(PRIVATE)),
                        hiddenFields(parent)));
    }

    @VisibleForTesting
    Optional<TypeElement> superclassOf(final TypeElement type) {
        return Optional.of(type.getSuperclass())
                .filter(DeclaredType.class::isInstance)
                .map(parent -> (TypeElement) types.asElement(parent));
    }

    @VisibleForTesting
    Stream<Member> read(final TypeUse use, final TypeElement type, final Stream<? extends Element> found) {
        final var site = siteOf(use);
        return found.filter(member -> kindOf(member).isPresent() && !isOfObject(member))
                .map(member -> member(use, type, site, member));
    }

    // A wildcard is captured, so that the compiler can tell what the value of a type variable is.
    @VisibleForTesting
    DeclaredType siteOf(final TypeUse use) {
        final var declared = (DeclaredType) use.getType();
        return (DeclaredType) (hasWildcard(use) ? types.capture(declared) : declared);
    }

    @VisibleForTesting
    boolean hasWildcard(final TypeUse use) {
        return use.getArguments().stream().anyMatch(argument -> argument.getType() instanceof WildcardType);
    }

    @VisibleForTesting
    boolean isOfObject(final Element member) {
        return ((TypeElement) requireNonNull(member.getEnclosingElement()))
                .getQualifiedName()
                .contentEquals(OBJECT);
    }

    // The names of the kinds of javac are the names of the kinds of the SPI.
    @VisibleForTesting
    Optional<Member.Kind> kindOf(final Element member) {
        return Optional.of(member.getKind()).filter(READABLE::contains).map(kind -> Member.Kind.valueOf(kind.name()));
    }

    @VisibleForTesting
    Member member(final TypeUse use, final TypeElement type, final DeclaredType site, final Element member) {
        final var declaring = (TypeElement) requireNonNull(member.getEnclosingElement());
        final var arguments = argumentsOf(use, declaring);
        final var signature = types.asMemberOf(site, member);
        final var kind = kindOf(member).orElseThrow();
        return new Member(
                kind,
                member.getSimpleName().toString(),
                typeOf(use, member, signature, arguments),
                parameters(use, member, signature, arguments),
                member.getModifiers(),
                !declaring.equals(type),
                member);
    }

    // The type argument for each type variable of the class that declares a member. A wildcard with an upper bound
    // gives its bound, which is what a read gives. Each other wildcard is left to the captured type.
    @VisibleForTesting
    Map<Element, TypeUse> argumentsOf(final TypeUse use, final TypeElement declaring) {
        final var described = supertypes.asSuper(use, declaring).orElse(use);
        final var parameters = declaring.getTypeParameters();
        return range(0, Math.min(parameters.size(), described.getArguments().size()))
                .boxed()
                .flatMap(index -> bounded(described.argument(index))
                        .map(argument -> Map.entry((Element) parameters.get(index), argument))
                        .stream())
                .collect(toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @VisibleForTesting
    Optional<TypeUse> bounded(final TypeUse argument) {
        final var type = argument.getType();
        if (!(type instanceof WildcardType)) {
            return Optional.of(argument);
        }
        return ((WildcardType) type).getExtendsBound() == null
                ? Optional.empty()
                : argument.getArguments().stream().findFirst();
    }

    @VisibleForTesting
    TypeUse typeOf(
            final TypeUse use,
            final Element member,
            final TypeMirror signature,
            final Map<Element, TypeUse> arguments) {
        if (member.getKind() == CONSTRUCTOR) {
            return use.withNullness(NON_NULL);
        }
        return substituted(use, member, declaredType(member), resultType(signature), arguments);
    }

    @VisibleForTesting
    TypeMirror declaredType(final Element member) {
        return member instanceof ExecutableElement ? ((ExecutableElement) member).getReturnType() : member.asType();
    }

    @VisibleForTesting
    TypeMirror resultType(final TypeMirror signature) {
        return signature instanceof ExecutableType ? ((ExecutableType) signature).getReturnType() : signature;
    }

    @VisibleForTesting
    List<Member.Parameter> parameters(
            final TypeUse use,
            final Element member,
            final TypeMirror signature,
            final Map<Element, TypeUse> arguments) {
        if (!(member instanceof ExecutableElement)) {
            return List.of();
        }
        final var declared = ((ExecutableElement) member).getParameters();
        final var actual = ((ExecutableType) signature).getParameterTypes();
        return range(0, declared.size())
                .mapToObj(index -> new Member.Parameter(
                        declared.get(index).getSimpleName().toString(),
                        substituted(
                                use, declared.get(index), declared.get(index).asType(), actual.get(index), arguments)))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    TypeUse substituted(
            final TypeUse use,
            final Element scope,
            final TypeMirror declared,
            final TypeMirror actual,
            final Map<Element, TypeUse> arguments) {
        final var result =
                supertypes.substitute(resolver.resolve(declared, scope), resolver.resolve(actual, scope), arguments);
        return hasWildcard(use) && result.getType().getKind() == TYPEVAR ? upperBound(result, scope) : result;
    }

    // A captured type variable has no name that code can write, so the value has the type of its bound.
    @VisibleForTesting
    TypeUse upperBound(final TypeUse captured, final Element scope) {
        final var bound = ((TypeVariable) captured.getType()).getUpperBound();
        return resolver.resolve(bound, scope).withNullness(captured.getNullness());
    }
}
