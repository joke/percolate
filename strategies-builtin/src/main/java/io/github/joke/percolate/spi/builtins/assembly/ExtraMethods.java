package io.github.joke.percolate.spi.builtins.assembly;

import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.assembly.Setters.property;
import static java.util.Locale.ROOT;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;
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
            final TypeUse target, final TypeUse builder, final Collection<String> methods, final ResolveCtx ctx) {
        final var fields = fields(target, ctx).collect(toUnmodifiableSet());
        final var accessors = accessors(target, builder, ctx).collect(toUnmodifiableList());
        final var known = concat(
                        fields.stream(),
                        accessors.stream().flatMap(accessor -> Stream.of(accessor.getName(), propertyOf(accessor))))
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

    // The names of the instance fields of the class and of its superclasses. A transient field holds no data of the
    // object.
    @VisibleForTesting
    static Stream<String> fields(final TypeUse type, final ResolveCtx ctx) {
        return ctx.everyMember(type).filter(ExtraMethods::isData).map(Member::getName);
    }

    @VisibleForTesting
    static boolean isData(final Member member) {
        return member.isField() && !member.isStatic() && !member.getModifiers().contains(TRANSIENT);
    }

    // The instance methods without parameters that give a value. One that gives the builder reads nothing.
    @VisibleForTesting
    static Stream<Member> accessors(final TypeUse type, final TypeUse builder, final ResolveCtx ctx) {
        return ctx.everyMember(type)
                .filter(member -> member.isMethod() && !member.isStatic())
                .filter(method -> method.getParameters().isEmpty()
                        && method.getType().getType().getKind() != VOID)
                .filter(method ->
                        !ctx.isSameType(ctx.erasure(method.getType().getType()), ctx.erasure(builder.getType())));
    }

    // The property that a getter reads, else the name of the method.
    @VisibleForTesting
    static String propertyOf(final Member accessor) {
        final var name = accessor.getName();
        return property(name, "get").or(() -> property(name, "is")).orElse(name);
    }

    @VisibleForTesting
    static String fold(final String name) {
        return name.toLowerCase(ROOT);
    }
}
