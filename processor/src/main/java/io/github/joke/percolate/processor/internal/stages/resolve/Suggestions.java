package io.github.joke.percolate.processor.internal.stages.resolve;

import jakarta.inject.Inject;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.Math.min;
import static java.lang.String.join;
import static java.util.Comparator.comparingInt;

// Parts of the text for an unknown name: the names that exist, and the one that the author probably meant.
@NoArgsConstructor(onConstructor_ = @Inject)
public class Suggestions {

    private static final int MOST_EDITS = 2;

    // The name among candidates that differs only in case, or else by the fewest characters.
    @VisibleForTesting
    Optional<String> similar(final String name, final Collection<String> candidates) {
        return candidates.stream().filter(name::equalsIgnoreCase).findFirst().or(() -> candidates.stream()
                .filter(candidate -> distance(name, candidate) <= MOST_EDITS)
                .filter(candidate -> distance(name, candidate) < candidate.length())
                .min(comparingInt(candidate -> distance(name, candidate))));
    }

    // The question that proposes the similar name with the path before it, or an empty text.
    @VisibleForTesting
    String proposal(final String prefix, final String name, final Collection<String> candidates) {
        return similar(name, candidates)
                .map(found -> " Did you mean '" + prefix + found + "'?")
                .orElse("");
    }

    @VisibleForTesting
    String properties(final String type, final List<String> names) {
        return names.isEmpty() ? type + " has no property." : type + " has the properties " + join(", ", names) + ".";
    }

    // The number of characters to add, remove, replace or swap with the next one.
    @VisibleForTesting
    int distance(final String from, final String to) {
        final var cost = new int[from.length() + 1][to.length() + 1];
        for (var i = 0; i <= from.length(); i++) {
            for (var j = 0; j <= to.length(); j++) {
                cost[i][j] = cell(cost, from, to, i, j);
            }
        }
        return cost[from.length()][to.length()];
    }

    // The cost up to i and j: from an empty text it is the length of the other one.
    @VisibleForTesting
    int cell(final int[][] cost, final String from, final String to, final int i, final int j) {
        return i == 0 || j == 0 ? i + j : step(cost, from, to, i, j);
    }

    @VisibleForTesting
    int step(final int[][] cost, final String from, final String to, final int i, final int j) {
        final var replaced = cost[i - 1][j - 1] + (from.charAt(i - 1) == to.charAt(j - 1) ? 0 : 1);
        final var best = min(replaced, min(cost[i - 1][j], cost[i][j - 1]) + 1);
        return isSwap(from, to, i, j) ? min(best, cost[i - 2][j - 2] + 1) : best;
    }

    @VisibleForTesting
    boolean isSwap(final String from, final String to, final int i, final int j) {
        return i > 1 && j > 1 && from.charAt(i - 1) == to.charAt(j - 2) && from.charAt(i - 2) == to.charAt(j - 1);
    }
}
