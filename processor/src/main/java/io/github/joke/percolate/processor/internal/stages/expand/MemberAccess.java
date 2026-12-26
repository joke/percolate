package io.github.joke.percolate.processor.internal.stages.expand;

import jakarta.inject.Inject;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static javax.lang.model.element.ElementKind.CLASS;
import static javax.lang.model.element.ElementKind.CONSTRUCTOR;
import static javax.lang.model.element.Modifier.ABSTRACT;
import static javax.lang.model.element.Modifier.PRIVATE;
import static javax.lang.model.element.Modifier.PUBLIC;
import static javax.lang.model.element.Modifier.STATIC;
import static javax.lang.model.element.NestingKind.MEMBER;

// Which members of a class the generated class can use (design D2 of change accessible-members). It is in the package
// of the mapper, so the rule of Java for a different class applies: public, or not private in the same package, for the
// member and for its class. A member with a checked exception cannot be called either, and a constructor of a class
// that cannot be created never.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class MemberAccess {

    // ElementKind.RECORD does not exist in the Java 11 API of this module.
    private static final String RECORD_KIND = "RECORD";

    private final Elements elements;
    private final Types types;

    // Whether the generated class of a mapper in the package from can use member of the class type.
    @VisibleForTesting
    boolean isUsable(final Element member, final TypeElement type, final PackageElement from) {
        return isAccessibleClass(type, from)
                && isVisible(member, from)
                && checked(member).isEmpty();
    }

    // A nested class is only accessible if each class around it is.
    @VisibleForTesting
    boolean isAccessibleClass(final Element type, final PackageElement from) {
        return !(type instanceof TypeElement)
                || (isVisible(type, from) && isAccessibleClass(requireNonNull(type.getEnclosingElement()), from));
    }

    @VisibleForTesting
    boolean isVisible(final Element element, final PackageElement from) {
        final var modifiers = element.getModifiers();
        return modifiers.contains(PUBLIC)
                || (!modifiers.contains(PRIVATE)
                        && elements.getPackageOf(element).equals(from));
    }

    // Whether an instance of the class can be created with a constructor of it.
    @VisibleForTesting
    boolean isCreatable(final TypeElement type) {
        return isClassOrRecord(type.getKind()) && !type.getModifiers().contains(ABSTRACT) && !isInner(type);
    }

    @VisibleForTesting
    boolean isClassOrRecord(final ElementKind kind) {
        return kind == CLASS || RECORD_KIND.equals(kind.name());
    }

    // A class that needs an instance of the class around it.
    public boolean isInner(final TypeElement type) {
        return type.getNestingKind() == MEMBER && !type.getModifiers().contains(STATIC);
    }

    // The checked exceptions that a method or a constructor declares.
    @VisibleForTesting
    List<TypeMirror> checked(final Element member) {
        if (!(member instanceof ExecutableElement)) {
            return List.of();
        }
        return ((ExecutableElement) member)
                .getThrownTypes().stream()
                        .filter(thrown -> !isUnchecked(thrown))
                        .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isUnchecked(final TypeMirror thrown) {
        return isSubtype(thrown, "java.lang.RuntimeException") || isSubtype(thrown, "java.lang.Error");
    }

    @VisibleForTesting
    boolean isSubtype(final TypeMirror type, final String supertype) {
        return types.isSubtype(type, elements.getTypeElement(supertype).asType());
    }

    // Whether code of the package from can write the type: each class that it names is accessible.
    @VisibleForTesting
    boolean isNameable(final TypeMirror type, final PackageElement from) {
        if (type instanceof DeclaredType) {
            return isNameableClass((DeclaredType) type, from);
        }
        if (type instanceof ArrayType) {
            return isNameable(((ArrayType) type).getComponentType(), from);
        }
        return !(type instanceof WildcardType) || isNameableBound((WildcardType) type, from);
    }

    @VisibleForTesting
    boolean isNameableClass(final DeclaredType type, final PackageElement from) {
        return isAccessibleClass(type.asElement(), from)
                && type.getTypeArguments().stream().allMatch(argument -> isNameable(argument, from));
    }

    @VisibleForTesting
    boolean isNameableBound(final WildcardType type, final PackageElement from) {
        return Stream.of(type.getExtendsBound(), type.getSuperBound())
                .filter(Objects::nonNull)
                .allMatch(bound -> isNameable(bound, from));
    }

    // Why a member that is not usable is not. A member that Java lets the generated class call, and that declares no
    // checked exception, is left out for its types.
    @VisibleForTesting
    String reason(final Element member, final PackageElement from) {
        final var owner = ((TypeElement) requireNonNull(member.getEnclosingElement())).getQualifiedName();
        final var name = (member.getKind() == CONSTRUCTOR ? "the constructor " : "") + member + " of " + owner;
        final var thrown = checked(member);
        return thrown.isEmpty()
                ? name + inaccessibility(member, from) + " accessible from the generated class"
                : name + " declares throws "
                        + thrown.stream().map(TypeMirror::toString).collect(joining(", "));
    }

    // A member that Java lets the generated class call is left out for its types.
    @VisibleForTesting
    String inaccessibility(final Element member, final PackageElement from) {
        return isVisible(member, from) && isAccessibleClass(requireNonNull(member.getEnclosingElement()), from)
                ? " has a type that is not"
                : " is not";
    }
}
