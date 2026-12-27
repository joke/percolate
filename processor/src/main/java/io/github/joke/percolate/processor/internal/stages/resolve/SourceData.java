package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.Character.isUpperCase;
import static java.lang.Character.toLowerCase;
import static java.util.stream.Collectors.toUnmodifiableList;
import static javax.lang.model.element.Modifier.ABSTRACT;
import static javax.lang.model.element.Modifier.TRANSIENT;
import static javax.lang.model.type.TypeKind.VOID;

// The properties of a source that percolate asks for (design D4 of change check-unmapped-properties): a name that a
// path can read and that is data. Data is an instance field that is not transient, of the class or a superclass, or
// an abstract accessor whose result is not the class itself. A name without a field is calculated, and a field that
// no path can read cannot be mapped. Names are compared without their case.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class SourceData {

    private final SourceReads reads;

    // The names that are asked for at a source that can have each of the types, each one time.
    @VisibleForTesting
    List<String> names(final List<TypeUse> types, final ResolveCtx ctx) {
        return types.stream().flatMap(type -> of(type, ctx)).distinct().collect(toUnmodifiableList());
    }

    // The class whose data a source of the type has: that of the value of a presence type, else the type itself.
    @VisibleForTesting
    TypeUse value(final TypeUse type, final ResolveCtx ctx) {
        return reads.value(type, ctx);
    }

    // In the order of the properties that a path can read. One datum is asked for under one name.
    @VisibleForTesting
    Stream<String> of(final TypeUse type, final ResolveCtx ctx) {
        final var properties = reads.properties(type, ctx);
        final var value = reads.value(type, ctx);
        final var asked = ctx.everyMember(value)
                .flatMap(member -> candidates(member, value, ctx))
                .collect(toUnmodifiableList());
        return properties.stream().filter(property -> isAsked(property, asked, properties));
    }

    // The names that can stand for the datum of a member, the preferred one first, or none for a member without data.
    @VisibleForTesting
    Stream<List<String>> candidates(final Member member, final TypeUse type, final ResolveCtx ctx) {
        if (isField(member)) {
            return Stream.of(List.of(member.getName()));
        }
        return isAbstractAccessor(member, type, ctx)
                ? Stream.of(List.of(propertyOf(member.getName()), member.getName()))
                : Stream.empty();
    }

    // Whether the property is the first name of a datum that a path can read.
    @VisibleForTesting
    boolean isAsked(final String property, final List<List<String>> data, final List<String> properties) {
        return data.stream().anyMatch(candidates -> candidates.stream()
                .flatMap(candidate -> properties.stream().filter(candidate::equalsIgnoreCase))
                .findFirst()
                .filter(property::equals)
                .isPresent());
    }

    @VisibleForTesting
    boolean isField(final Member member) {
        return member.isField() && !member.isStatic() && !member.getModifiers().contains(TRANSIENT);
    }

    @VisibleForTesting
    boolean isAbstractAccessor(final Member member, final TypeUse type, final ResolveCtx ctx) {
        return member.isMethod()
                && member.getModifiers().contains(ABSTRACT)
                && member.getParameters().isEmpty()
                && isOtherValue(member, type, ctx);
    }

    // A result that is no value reads nothing, and one of the class itself is a method such as copy().
    @VisibleForTesting
    boolean isOtherValue(final Member accessor, final TypeUse type, final ResolveCtx ctx) {
        final var result = accessor.getType().getType();
        return result.getKind() != VOID && !ctx.isSameType(ctx.erasure(result), ctx.erasure(type.getType()));
    }

    // The property that a getter reads, else the name of the method.
    @VisibleForTesting
    String propertyOf(final String accessor) {
        return Stream.of("get", "is")
                .filter(prefix -> isGetter(accessor, prefix))
                .map(prefix -> decapitalized(accessor.substring(prefix.length())))
                .findFirst()
                .orElse(accessor);
    }

    @VisibleForTesting
    boolean isGetter(final String accessor, final String prefix) {
        return accessor.length() > prefix.length()
                && accessor.startsWith(prefix)
                && isUpperCase(accessor.charAt(prefix.length()));
    }

    @VisibleForTesting
    String decapitalized(final String name) {
        return toLowerCase(name.charAt(0)) + name.substring(1);
    }
}
