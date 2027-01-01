package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.directive.Reversal;
import jakarta.inject.Inject;
import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// What the branches of the first method become in the reverse, as each branch states itself. An own branch of the
// reverse
// does not replace a statement.
@NoArgsConstructor(onConstructor_ = @Inject)
class BranchReversal {

    @VisibleForTesting
    void reverse(final Reversed reversed, final Derived derived) {
        final var branches = reversed.getFirst().getBranches();
        branches.stream()
                .flatMap(branch -> error(reversed, branch).stream())
                .distinct()
                .forEach(derived.getErrors()::add);
        branches.stream()
                .flatMap(branch -> replacement(reversed, branch).stream())
                .forEach(derived.getBranches()::add);
    }

    // Why the branch has no reverse, or empty if its reader states what it becomes.
    @VisibleForTesting
    Optional<String> error(final Reversed reversed, final DirectiveInput branch) {
        final var start = "a branch of " + reversed.firstName() + " has no reverse";
        return branch.getReversal()
                .map(reversal -> reversal.getRefusal().map(reason -> start + ": " + reason))
                .orElseGet(() -> Optional.of(start + ". Declare the mapping of this method itself"));
    }

    // The replacement stands at the declaration of the reverse.
    @VisibleForTesting
    Optional<DirectiveInput> replacement(final Reversed reversed, final DirectiveInput branch) {
        return branch.getReversal()
                .flatMap(Reversal::getReplacement)
                .map(found -> found.withSubject(reversed.getSubject()));
    }
}
