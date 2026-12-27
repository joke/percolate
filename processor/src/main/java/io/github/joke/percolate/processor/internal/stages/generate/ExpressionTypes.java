package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.processor.internal.graph.Expr.Step;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule.Kind;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Rule.Kind.COPY;
import static io.github.joke.percolate.spi.Rule.Kind.WRAP;

// Which type the compiler gives to a generated expression, and whether it is the declared one.
@RequiredArgsConstructor
class ExpressionTypes {

    // The types that a mark for unmodifiable can be applied to.
    private static final Set<String> WRAPPED = Set.of(
            "java.util.List",
            "java.util.Set",
            "java.util.Collection",
            "java.util.Map",
            "java.util.SequencedMap",
            "java.util.SortedMap",
            "java.util.NavigableMap");

    // The kinds of a step that creates a collection.
    private static final Set<Kind> CREATING = Set.of(COPY, WRAP);

    private final ResolveCtx ctx;

    // The type that the compiler gives to the expression of value.
    @VisibleForTesting
    TypeMirror actualType(final Expr value) {
        final var type = typeOf(value);
        return value.getStep()
                .flatMap(step -> step.getRule()
                        .getCall()
                        .map(call -> call.getMethod().getReturnType())
                        .or(() -> passedOn(step, type).filter(passed -> !isWrapped(value, step))))
                .orElse(type);
    }

    // A copy of a container, and a List or a Set with one value, are made with the diamond. Without a target type, its
    // type is the class of the result, for
    // example ArrayList for a List, and a container of such values is no container of the declared type. An array is
    // copied as its own type. A step that maps a value to a copy of itself and gives it back gives the type of that
    // copy, too.
    @VisibleForTesting
    boolean isCopy(final Expr value, final TypeMirror declared) {
        return value.getStep()
                        .filter(step -> makesCopy(value, step) && !isWrapped(value, step))
                        .isPresent()
                && ctx.isDeclared(declared);
    }

    // A collection that is wrapped for a target that is marked as unmodifiable has the declared type: the code names
    // its
    // type arguments, and a cast around it is a warning.
    @VisibleForTesting
    boolean isWrapped(final Expr value, final Step step) {
        return CREATING.contains(step.getRule().getKind())
                && value.getType().isUnmodifiable()
                && isWrappable(typeOf(value));
    }

    @VisibleForTesting
    boolean isWrappable(final TypeMirror type) {
        return ctx.asTypeElement(type)
                .filter(element -> WRAPPED.contains(element.getQualifiedName().toString()))
                .isPresent();
    }

    @VisibleForTesting
    boolean makesCopy(final Expr value, final Step step) {
        return step.getRule().getKind() == COPY
                || isNewCollection(value, step)
                || step.getBodies().stream()
                        .filter(body -> givesBack(value, step))
                        .anyMatch(body -> isCopyOf(step.getOperands().get(0), body.getResult()));
    }

    // Whether the step puts one value into a List or a Set, which is a new collection.
    @VisibleForTesting
    boolean isNewCollection(final Expr value, final Step step) {
        return step.getRule().getKind() == WRAP && (ctx.isList(typeOf(value)) || ctx.isSet(typeOf(value)));
    }

    // Whether the step gives the type of its operand back. A step to an Optional or a Mono of the copy does not.
    @VisibleForTesting
    boolean givesBack(final Expr value, final Step step) {
        return ctx.isSameType(typeOf(value), typeOf(step.getOperands().get(0)));
    }

    // Whether result is a copy of the value of operand, with the same Java type.
    @VisibleForTesting
    boolean isCopyOf(final Expr operand, final Expr result) {
        return isCopy(result, typeOf(result)) && ctx.isSameType(typeOf(operand), typeOf(result));
    }

    @VisibleForTesting
    boolean isOtherType(final TypeMirror actual, final TypeMirror declared) {
        return !ctx.isSameType(actual, declared) && isReference(declared) && !isBoxedTo(actual, declared);
    }

    @VisibleForTesting
    boolean isReference(final TypeMirror type) {
        return ctx.isDeclared(type) || ctx.isArray(type);
    }

    // A primitive value is boxed to its own wrapper type without a cast.
    @VisibleForTesting
    boolean isBoxedTo(final TypeMirror actual, final TypeMirror declared) {
        return ctx.isPrimitive(actual) && ctx.isSameType(ctx.boxed(actual), declared);
    }

    // The type of the source of a step that gives its one input unchanged, or a copy of it. An array is only used or
    // copied as its own type.
    @VisibleForTesting
    Optional<TypeMirror> passedOn(final Step step, final TypeMirror type) {
        return step.getOperands().size() == 1
                        && ctx.isSameType(
                                step.getRule().getPremises().get(0).getType().getType(), type)
                ? Optional.of(typeOf(step.getOperands().get(0)))
                : Optional.empty();
    }

    @VisibleForTesting
    TypeMirror typeOf(final Expr value) {
        return value.getType().getType();
    }
}
