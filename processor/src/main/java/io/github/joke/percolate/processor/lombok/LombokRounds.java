package io.github.joke.percolate.processor.lombok;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.inject.Singleton;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.VisibleForTesting;

// All that percolate knows about Lombok (change wait-for-lombok). Lombok adds members to classes that already exist,
// and
// a class without them looks complete. So percolate must not read the classes until Lombok is done. After each round
// with new classes, Lombok forces two more rounds: in the first one all members exist except those of @Delegate, in the
// second one those also exist. The annotations of Lombok stay visible, so they do not show that Lombok is done.
//
// The package is one of those that can read raw annotations. It looks only for the annotations of Lombok.
@Singleton
public class LombokRounds {

    private static final int QUIET_ROUNDS = 2;

    private static final String LOMBOK_PACKAGE = "lombok.";

    private final boolean lombokProcesses;

    // Whether a class of this or of an earlier round has an annotation of Lombok.
    private boolean used;

    // The rounds without new classes since the last round that had some.
    private int quiet;

    // Written out because Lombok does not copy the @Named qualifier to a generated constructor parameter.
    @Inject
    public LombokRounds(@Named("lombokProcesses") final boolean lombokProcesses) {
        this.lombokProcesses = lombokProcesses;
    }

    // Called one time at the end of each round, with the new classes of this round: can percolate read the classes now?
    // A class that uses no Lombok also waits if a different one uses it, because a mapper can read both.
    public boolean isDone(final Set<TypeElement> newClasses) {
        countQuietRounds(newClasses);
        rememberUse(newClasses);
        return !used || quiet >= QUIET_ROUNDS;
    }

    // A round with new classes starts the count again, also for a class that a processor generated.
    @VisibleForTesting
    void countQuietRounds(final Set<TypeElement> newClasses) {
        quiet = newClasses.isEmpty() ? quiet + 1 : 0;
    }

    // The classes are not read without the processor of Lombok.
    @VisibleForTesting
    void rememberUse(final Set<TypeElement> newClasses) {
        used = used || (lombokProcesses && newClasses.stream().anyMatch(this::usesLombok));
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
