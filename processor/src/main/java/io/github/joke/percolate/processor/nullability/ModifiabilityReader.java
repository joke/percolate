package io.github.joke.percolate.processor.nullability;

import io.github.joke.percolate.spi.type.Modifiability;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import javax.lang.model.AnnotatedConstruct;
import javax.lang.model.element.AnnotationMirror;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE;
import static io.github.joke.percolate.spi.type.Modifiability.UNMODIFIABLE;
import static io.github.joke.percolate.spi.type.Modifiability.VIEW;
import static java.util.stream.Collectors.toUnmodifiableSet;

// The one reader of the marks for modifiability (design D6 of change add-unmodifiable-collections). Only the simple
// name of an annotation counts, from each package. The places are those of the nullness, in the same order, and the
// first one with an answer decides. A mark of a class or a package does not count. Contradictory annotations at one
// place give no answer at this place.
final class ModifiabilityReader {

    private static final Map<String, Modifiability> NAMES = Map.of(
            "Unmodifiable", UNMODIFIABLE,
            "Unmutable", UNMODIFIABLE,
            "Immutable", UNMODIFIABLE,
            "UnmodifiableView", VIEW,
            "Modifiable", MODIFIABLE,
            "Mutable", MODIFIABLE);

    @VisibleForTesting
    Modifiability read(final List<List<AnnotatedConstruct>> places) {
        return places.stream()
                .map(this::annotated)
                .flatMap(Optional::stream)
                .findFirst()
                .orElse(MODIFIABLE);
    }

    // A view is unmodifiable too, so the two do not contradict each other, and the view decides.
    @VisibleForTesting
    Optional<Modifiability> annotated(final List<AnnotatedConstruct> place) {
        final var marks = marks(place);
        if (marks.contains(MODIFIABLE)) {
            return Optional.of(MODIFIABLE).filter(mark -> marks.size() == 1);
        }
        return marks.contains(VIEW) ? Optional.of(VIEW) : marks.stream().findFirst();
    }

    @VisibleForTesting
    Set<Modifiability> marks(final List<AnnotatedConstruct> place) {
        return place.stream()
                .flatMap(construct -> construct.getAnnotationMirrors().stream())
                .map(this::simpleName)
                .map(NAMES::get)
                .filter(Objects::nonNull)
                .collect(toUnmodifiableSet());
    }

    @VisibleForTesting
    String simpleName(final AnnotationMirror mirror) {
        return mirror.getAnnotationType().asElement().getSimpleName().toString();
    }
}
