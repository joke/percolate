package io.github.joke.percolate.processor.internal.stages.resolve;

import jakarta.inject.Inject;
import java.util.Collection;
import java.util.Optional;
import java.util.function.Function;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.Character.toUpperCase;

// The rule for the names of a target: a name stands for the candidate with the same name, or else for the one whose
// name differs only in the case of the first letter. No accessor reads a target, so no accessor has a part in it.
@NoArgsConstructor(onConstructor_ = @Inject)
public class TargetNames {

    @VisibleForTesting
    <T> Optional<T> match(final String name, final Collection<T> candidates, final Function<T, String> named) {
        return candidates.stream()
                .filter(candidate -> named.apply(candidate).equals(name))
                .findFirst()
                .or(() -> candidates.stream()
                        .filter(candidate -> capitalized(named.apply(candidate)).equals(capitalized(name)))
                        .findFirst());
    }

    @VisibleForTesting
    String capitalized(final String name) {
        return name.isEmpty() ? name : toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
