package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ContainerView;
import io.github.joke.percolate.spi.Presence;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.TypeUse;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Nullability.NULLABLE;
import static io.github.joke.percolate.spi.TypeUse.nonNull;

// What the structure rule asks about a type: its containers, its supertypes, and if it can be absent.
@RequiredArgsConstructor
class TypeShapes {

    private final ResolveCtx ctx;

    @VisibleForTesting
    boolean canBeAbsent(final TypeUse type) {
        return type.canBeAbsent(ctx);
    }

    // Whether a part has a mark for modifiability that only a mapping of it can give. A value that can be absent is not
    // mapped as it is: its present value is.
    @VisibleForTesting
    boolean hasPartToMap(final TypeUse source, final TypeUse target) {
        return !canBeAbsent(source) && !source.partsAgree(target);
    }

    // Whether the value of a type that can be absent can be read without blocking.
    @VisibleForTesting
    boolean isReadable(final TypeUse type) {
        return ctx.containerOf(type.withNullness(NON_NULL))
                .map(ContainerView::getContainer)
                .filter(Presence.class::isInstance)
                .map(Presence.class::cast)
                .map(presence -> presence.valueOrNull(CodeBlock.of("")).isPresent())
                .orElse(true);
    }

    // A primitive value also feeds each supertype of its wrapper type. An array of a different component is mapped
    // element by element.
    @VisibleForTesting
    boolean isSupertype(final TypeUse source, final TypeUse target) {
        final var from = source.getType();
        final var to = target.getType();
        if (isOtherArray(from, to)) {
            return false;
        }
        return isBoxed(from, to) ? isWrapperSupertype(from, target) : ctx.fits(source, target);
    }

    @VisibleForTesting
    boolean isOtherArray(final TypeMirror from, final TypeMirror to) {
        return ctx.isArray(from) && ctx.isArray(to) && !ctx.isSameType(from, to);
    }

    @VisibleForTesting
    boolean isBoxed(final TypeMirror from, final TypeMirror to) {
        return ctx.isPrimitive(from) && !ctx.isPrimitive(to);
    }

    // The wrapper type itself is a conversion, and only its supertypes are a case of their own.
    @VisibleForTesting
    boolean isWrapperSupertype(final TypeMirror primitive, final TypeUse target) {
        final var boxed = ctx.boxed(primitive);
        return !ctx.isSameType(boxed, target.getType()) && ctx.fits(nonNull(boxed), target);
    }

    // A source can be a subtype of a sequence. A target is the container itself.
    @VisibleForTesting
    boolean isSequence(final TypeUse source) {
        return ctx.viewOf(source).filter(ContainerView::isSequence).isPresent();
    }

    @VisibleForTesting
    boolean isSequenceItself(final TypeUse target) {
        return ctx.containerOf(target.withNullness(NON_NULL))
                .filter(ContainerView::isSequence)
                .isPresent();
    }

    @VisibleForTesting
    boolean isContainer(final TypeUse type) {
        return ctx.containerOf(type.withNullness(NON_NULL)).isPresent();
    }

    @VisibleForTesting
    boolean isString(final TypeUse type) {
        return ctx.isType(type.getType(), "java.lang.String");
    }

    // Whether a null content gives an absent target: the target itself is nullable, or it is a presence type that takes
    // null as its content.
    @VisibleForTesting
    boolean takesNull(final TypeUse target, final TypeUse content) {
        return content.equals(target.withNullness(NON_NULL)) ? target.isNullable() : isNullableContent(target, content);
    }

    @VisibleForTesting
    boolean isNullableContent(final TypeUse target, final TypeUse content) {
        return ctx.containerOf(target.withNullness(NON_NULL))
                .filter(view -> view.element().withNullness(NON_NULL).equals(content))
                .map(ContainerView::getContainer)
                .filter(Presence.class::isInstance)
                .map(Presence.class::cast)
                .filter(presence -> presence.contentNullness() == NULLABLE)
                .isPresent();
    }
}
