package io.github.joke.percolate.processor.lombok;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.Math.max;

// All that percolate knows about Lombok (change wait-for-lombok). Lombok adds members to classes that already exist,
// and a class without them looks complete. So percolate must not read the classes until Lombok is done.
// After a round with new classes, Lombok forces more rounds without new classes. All members exist when the second of
// these rounds starts. A Lombok class that a processor generates directly after other new classes can take one round
// more. The annotations of Lombok stay visible, so they do not show that Lombok is done.
//
// The package is one of those that can read raw annotations. It looks only for the annotations of Lombok.
@Singleton
public class LombokRounds {

    private static final int QUIET_ROUNDS = 2;

    private static final int QUIET_ROUNDS_IN_A_CHAIN = 3;

    private static final String LOMBOK_PACKAGE = "lombok.";

    private final boolean lombokProcesses;

    // Whether a class of this or of an earlier round has an annotation of Lombok.
    private boolean used;

    // Whether the previous round had new classes.
    private boolean followsClasses;

    // The rounds without new classes that are still necessary.
    private int missing;

    // Written out because Lombok does not copy the @Named qualifier to a generated constructor parameter.
    @Inject
    public LombokRounds(@Named("lombokProcesses") final boolean lombokProcesses) {
        this.lombokProcesses = lombokProcesses;
    }

    // Called one time at the end of each round, with the new classes of this round: can percolate read the classes now?
    // A class that uses no Lombok also waits if a different one uses it, because a mapper can read both.
    public boolean isDone(final Set<TypeElement> newClasses) {
        final var lombok = hasLombokClass(newClasses);
        used = used || lombok;
        missing = max(missing - 1, quietRounds(newClasses, lombok));
        followsClasses = !newClasses.isEmpty();
        return !used || missing <= 0;
    }

    // The rounds without new classes that the classes of this round need. A later round does not shorten the wait for
    // the classes of an earlier one.
    @VisibleForTesting
    int quietRounds(final Set<TypeElement> newClasses, final boolean lombok) {
        if (newClasses.isEmpty()) {
            return 0;
        }
        return followsClasses && lombok ? QUIET_ROUNDS_IN_A_CHAIN : QUIET_ROUNDS;
    }

    // The classes are not read without the processor of Lombok.
    @VisibleForTesting
    boolean hasLombokClass(final Set<TypeElement> newClasses) {
        return lombokProcesses && newClasses.stream().anyMatch(this::usesLombok);
    }

    // Whether the element or one of its members, at any depth, has an annotation of Lombok.
    @VisibleForTesting
    boolean usesLombok(final Element element) {
        return element.getAnnotationMirrors().stream()
                        .map(mirror -> (TypeElement) mirror.getAnnotationType().asElement())
                        .anyMatch(type -> type.getQualifiedName().toString().startsWith(LOMBOK_PACKAGE))
                || element.getEnclosedElements().stream().anyMatch(this::usesLombok);
    }
}
