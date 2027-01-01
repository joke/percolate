package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.construction.Construction;
import io.github.joke.percolate.spi.construction.Shape;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.construction.Shape.refused;
import static java.lang.String.join;
import static java.util.Comparator.comparingInt;
import static java.util.stream.Collectors.toUnmodifiableList;

// How a type is built: the shape with the lowest order of all that the forms of construction give. The declarations of
// a method
// have no effect on it, so this one place knows the properties of a target type.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class Shapes {

    private final List<Construction> constructions;

    public Optional<Form> of(final TypeUse target, final ResolveCtx ctx) {
        final var forms = constructions.stream()
                .flatMap(construction ->
                        construction.constructions(target, ctx).map(shape -> new Form(construction.getClass(), shape)))
                .sorted(comparingInt(form -> form.getShape().getOrder()))
                .collect(toUnmodifiableList());
        return forms.stream().findFirst().map(first -> single(first, forms, target, ctx));
    }

    // Two forms of the same order are two ways to build the type, and percolate never chooses between them.
    @VisibleForTesting
    Form single(final Form first, final List<Form> forms, final TypeUse target, final ResolveCtx ctx) {
        final var order = first.getShape().getOrder();
        final var rivals = forms.stream()
                .filter(form -> form.getShape().getOrder() == order)
                .collect(toUnmodifiableList());
        if (rivals.stream().skip(1).findAny().isEmpty()) {
            return first;
        }
        final var names = rivals.stream()
                .map(form -> form.getStrategy().getName())
                .sorted()
                .collect(toUnmodifiableList());
        return new Form(
                first.getStrategy(),
                refused(
                        order,
                        "the extensions " + join(" and ", names) + " both say how " + ctx.simpleName(target)
                                + " is built"));
    }

    // A shape with the class of the extension that gives it.
    @Value
    public static class Form {
        Class<? extends Extension> strategy;
        Shape shape;
    }
}
