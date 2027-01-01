package io.github.joke.percolate.processor.internal.stages.expand;

import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.processor.nullability.Supertypes;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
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

import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.type.TypeUse.nonNull;
import static java.util.Objects.requireNonNull;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableMap;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;
import static javax.lang.model.element.ElementKind.CONSTRUCTOR;
import static javax.lang.model.element.ElementKind.ENUM_CONSTANT;
import static javax.lang.model.element.ElementKind.FIELD;
import static javax.lang.model.element.ElementKind.METHOD;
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
        return read(
                use,
                type,
                elements.getAllMembers(type).stream().filter(member -> !isHidden(member, type) && wanted.test(member)));
    }

    // Java reads the field of the class that is nearest to type, so a field of a superclass with the same name cannot
    // be read through type, whatever the access or the static modifier of the nearer one. getAllMembers lists both.
    @VisibleForTesting
    boolean isHidden(final Element member, final TypeElement type) {
        return member.getKind() == FIELD && isDeclaredBelow(member, type);
    }

    @VisibleForTesting
    boolean isDeclaredBelow(final Element field, final TypeElement type) {
        return !type.equals(field.getEnclosingElement())
                && (declaresField(type, field)
                        || superclassOf(type)
                                .filter(parent -> isDeclaredBelow(field, parent))
                                .isPresent());
    }

    @VisibleForTesting
    boolean declaresField(final TypeElement type, final Element field) {
        return type.getEnclosedElements().stream()
                .anyMatch(member ->
                        member.getKind() == FIELD && member.getSimpleName().equals(field.getSimpleName()));
    }

    // As members, and the fields of the superclasses that Java does not count as members: the private ones, and the
    // package-private ones of a different package.
    @VisibleForTesting
    Stream<Member> everyMember(final TypeUse use, final TypeElement type) {
        final var members = elements.getAllMembers(type);
        final var hidden = superFields(type).filter(not(members::contains));
        return read(use, type, concat(members.stream(), hidden));
    }

    @VisibleForTesting
    Stream<? extends Element> superFields(final TypeElement type) {
        return superclassOf(type).stream()
                .flatMap(parent -> concat(
                        parent.getEnclosedElements().stream().filter(member -> member.getKind() == FIELD),
                        superFields(parent)));
    }

    @VisibleForTesting
    Optional<TypeElement> superclassOf(final TypeElement type) {
        return Optional.of(type.getSuperclass())
                .filter(DeclaredType.class::isInstance)
                .map(parent -> (TypeElement) types.asElement(parent));
    }

    @VisibleForTesting
    Stream<Member> read(final TypeUse use, final TypeElement type, final Stream<? extends Element> found) {
        return found.filter(member -> kindOf(member).isPresent() && !isOfObject(member))
                .map(member -> member(use, type, member));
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
    Member member(final TypeUse use, final TypeElement type, final Element member) {
        final var declaring = (TypeElement) requireNonNull(member.getEnclosingElement());
        final var site = siteOf(use);
        final var arguments = argumentsOf(captured(use, site), declaring);
        final var signature = types.asMemberOf(site, member);
        final var kind = kindOf(member).orElseThrow();
        return new Member(
                kind,
                member.getSimpleName().toString(),
                typeOf(use, member, signature, arguments),
                parameters(use, member, signature, arguments),
                typeVariables(member),
                member.getModifiers(),
                !declaring.equals(type),
                member);
    }

    @VisibleForTesting
    List<TypeUse> typeVariables(final Element member) {
        return member instanceof ExecutableElement
                ? ((ExecutableElement) member)
                        .getTypeParameters().stream()
                                .map(parameter -> nonNull(parameter.asType()))
                                .collect(toUnmodifiableList())
                : List.of();
    }

    // A type with wildcards has its members only when it is captured.
    @VisibleForTesting
    DeclaredType siteOf(final TypeUse use) {
        final var declared = (DeclaredType) use.getType();
        return (DeclaredType) (hasWildcard(use) ? types.capture(declared) : declared);
    }

    @VisibleForTesting
    boolean hasWildcard(final TypeUse use) {
        return use.getArguments().stream().anyMatch(argument -> argument.getType() instanceof WildcardType);
    }

    // The use of the captured type: each wildcard is replaced by its captured type, as javac sees the value. Its
    // nullness is that of an upper bound. The description must not name the bound itself, because a List of the
    // captured type is no List of the bound.
    @VisibleForTesting
    TypeUse captured(final TypeUse use, final DeclaredType site) {
        if (!hasWildcard(use)) {
            return use;
        }
        final var arguments = range(0, use.getArguments().size())
                .mapToObj(index ->
                        captured(use.argument(index), site.getTypeArguments().get(index)))
                .collect(toUnmodifiableList());
        return new TypeUse(site, use.getNullness(), arguments, use.getModifiability());
    }

    @VisibleForTesting
    TypeUse captured(final TypeUse argument, final TypeMirror captured) {
        final var type = argument.getType();
        if (!(type instanceof WildcardType)) {
            return argument;
        }
        final var bound = ((WildcardType) type).getExtendsBound() == null ? argument : argument.argument(0);
        return new TypeUse(captured, bound.getNullness(), List.of(), bound.getModifiability());
    }

    // The type argument for each type variable of the class that declares a member. A raw type has none.
    @VisibleForTesting
    Map<Element, TypeUse> argumentsOf(final TypeUse use, final TypeElement declaring) {
        final var described = supertypes.asSuper(use, declaring).orElse(use);
        final var parameters = declaring.getTypeParameters();
        return range(0, Math.min(parameters.size(), described.getArguments().size()))
                .boxed()
                .collect(toUnmodifiableMap(parameters::get, described::argument));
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

    // A captured type variable has no name that code can write, so a value of it has the type of its bound.
    @VisibleForTesting
    TypeUse upperBound(final TypeUse captured, final Element scope) {
        final var bound = ((TypeVariable) captured.getType()).getUpperBound();
        final var use = resolver.resolve(bound, scope).withNullness(captured.getNullness());
        return captured.isUnmodifiable() ? use.withModifiability(captured.getModifiability()) : use;
    }
}
