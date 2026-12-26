package io.github.joke.percolate.spi.builtins.assembly;

import io.github.joke.percolate.spi.ResolveCtx;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.assembly.Setters.property;
import static java.util.Locale.ROOT;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;
import static java.util.stream.Stream.iterate;
import static javax.lang.model.element.Modifier.ABSTRACT;
import static javax.lang.model.element.Modifier.TRANSIENT;
import static javax.lang.model.type.TypeKind.VOID;

// The methods of a builder that are no property of the class that it builds, such as the method of a Lombok @Singular
// field that adds one element. A name is no property if the class has no field and no accessor for it. This says
// something only if the other methods cover the data of the class: each instance field and each abstract accessor has a
// method of its name. Else a method with a different name can be the one that sets the rest, and each one is a
// property.
// Names are compared without their case.
@UtilityClass
class ExtraMethods {

    @VisibleForTesting
    static Set<String> of(
            final TypeElement target,
            final TypeElement builder,
            final Collection<String> methods,
            final ResolveCtx ctx) {
        final var fields = fields(target, ctx).collect(toUnmodifiableSet());
        final var accessors = accessors(target, builder, ctx).collect(toUnmodifiableList());
        final var known = concat(
                        fields.stream(),
                        accessors.stream().flatMap(accessor -> Stream.of(nameOf(accessor), propertyOf(accessor))))
                .map(ExtraMethods::fold)
                .collect(toUnmodifiableSet());
        final var data = concat(
                        fields.stream(),
                        accessors.stream()
                                .filter(accessor -> accessor.getModifiers().contains(ABSTRACT))
                                .map(ExtraMethods::propertyOf))
                .map(ExtraMethods::fold)
                .collect(toUnmodifiableSet());
        final var covered = methods.stream().map(ExtraMethods::fold).collect(toUnmodifiableSet());
        final var tellsSomething = covered.stream().anyMatch(known::contains) && covered.containsAll(data);
        return tellsSomething
                ? methods.stream()
                        .filter(method -> !known.contains(fold(method)))
                        .collect(toUnmodifiableSet())
                : Set.of();
    }

    // The names of the instance fields of type and of its superclasses. A transient field holds no data of the object.
    @VisibleForTesting
    static Stream<String> fields(final TypeElement type, final ResolveCtx ctx) {
        return iterate(
                        Optional.of(type),
                        Optional::isPresent,
                        found -> found.flatMap(child -> ctx.asTypeElement(ctx.superclassOf(child.asType()))))
                .flatMap(Optional::stream)
                .flatMap(ctx::membersOf)
                .filter(member -> isData(member, ctx))
                .map(member -> member.getSimpleName().toString());
    }

    @VisibleForTesting
    static boolean isData(final Element member, final ResolveCtx ctx) {
        return ctx.isField(member)
                && !ctx.isStatic(member)
                && !member.getModifiers().contains(TRANSIENT);
    }

    // The instance methods without parameters that give a value. One that gives the builder reads nothing.
    @VisibleForTesting
    static Stream<ExecutableElement> accessors(
            final TypeElement type, final TypeElement builder, final ResolveCtx ctx) {
        return ctx.membersOf(type)
                .filter(member -> ctx.isMethod(member) && !ctx.isStatic(member))
                .flatMap(member -> Stream.of((ExecutableElement) member)
                        .filter(method -> method.getParameters().isEmpty()
                                && method.getReturnType().getKind() != VOID)
                        .filter(method ->
                                !ctx.isSameType(ctx.erasure(method.getReturnType()), ctx.erasure(builder.asType()))));
    }

    @VisibleForTesting
    static String nameOf(final ExecutableElement accessor) {
        return accessor.getSimpleName().toString();
    }

    // The property that a getter reads, else the name of the method.
    @VisibleForTesting
    static String propertyOf(final ExecutableElement accessor) {
        final var name = nameOf(accessor);
        return property(name, "get").or(() -> property(name, "is")).orElse(name);
    }

    @VisibleForTesting
    static String fold(final String name) {
        return name.toLowerCase(ROOT);
    }
}
