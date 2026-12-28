package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.Spot;
import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// Where a diagnostic about the place of a goal points, for an error and for a warning.
@NoArgsConstructor(onConstructor_ = @Inject)
public class SpotSubjects {

    // The number of mappings of equal names that gives a position.
    private static final Set<Integer> SINGLE = Set.of(1);

    // The declaration of the target at the spot, else the mapping of equal names that fills its parent if there is one
    // only, else the method.
    @VisibleForTesting
    Subject of(final MapperContext ctx, final MethodPlan plan, final Spot spot) {
        final var element = plan.getMethod().getMethod();
        // Inside of an element, the declaration is the one of the target that has the elements.
        final var path = spot.isElement() ? spot.getTarget() : spot.getPath();
        final var declarations = Optional.ofNullable(ctx.getMethodDirectives()).stream()
                .flatMap(List::stream)
                .filter(directives -> directives.getMethod().getMethod().equals(element))
                .collect(toUnmodifiableList());
        return declarations.stream()
                .flatMap(directives -> directives.getBinds().stream())
                .filter(bind -> bind.getTargetPath().equals(path))
                .map(Bind::getSubject)
                .findFirst()
                .or(() -> filled(declarations, path))
                .orElseGet(() -> Subjects.of(element, null, null));
    }

    @VisibleForTesting
    Optional<Subject> filled(final List<MethodDirectives> declarations, final List<String> path) {
        if (path.isEmpty()) {
            return Optional.empty();
        }
        final var parent = path.subList(0, path.size() - 1);
        final var fills = declarations.stream()
                .flatMap(directives -> directives.getFills().stream())
                .filter(fill -> fill.getTargetPath().equals(parent))
                .collect(toUnmodifiableList());
        return SINGLE.contains(fills.size()) ? Optional.of(fills.get(0).getSubject()) : Optional.empty();
    }
}
