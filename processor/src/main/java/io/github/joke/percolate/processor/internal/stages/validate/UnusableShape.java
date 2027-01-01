package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.stages.resolve.Shapes;
import io.github.joke.percolate.spi.construction.Property;
import io.github.joke.percolate.spi.conversion.Decline;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;

// The decline of the engine: the type at the gap has a form that it cannot use, because the form needs parts and no
// declaration supplies one. It is derived only for a report, so a mapper with a plan does not pay for it.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class UnusableShape {

    private final Shapes shapes;

    @VisibleForTesting
    Optional<Decline> of(final MapperContext ctx, final GoalNode goal) {
        if (goal.getGoal().getBinding().isBuilt()) {
            return Optional.empty();
        }
        final var target = goal.getGoal().target();
        return Optional.ofNullable(ctx.getResolveCtx())
                .flatMap(resolveCtx -> shapes.of(target.withNullness(NON_NULL), resolveCtx))
                .filter(form -> form.getShape().getRefusal().isEmpty())
                .map(form -> mandatory(form.getShape().getProperties()))
                .filter(names -> !names.isEmpty())
                .map(names -> decline(target, names));
    }

    @VisibleForTesting
    List<String> mandatory(final List<Property> properties) {
        return properties.stream()
                .filter(Property::isMandatory)
                .map(Property::getName)
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    Decline decline(final TypeUse target, final List<String> names) {
        final var parts = names.stream().map(name -> "'" + name + "'").collect(joining(", "));
        return Decline.of("building " + target.text(), "nothing supplies " + parts)
                .correcting("Name " + parts + " of " + target.text() + " with @Map");
    }
}
