package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.Place;
import java.util.List;
import java.util.stream.Stream;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.Goal.ARGUMENT;
import static java.lang.String.join;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// The place of a goal in one plan, for the text of an error (design D5 of change conversion-goals). The search does not
// know it: a goal can have more places than one.
@Value
public class Spot implements Place {

    String method;

    // How often the goal is asked for each element of something.
    int elements;

    // The target that contains the elements, or the target itself.
    List<String> target;

    // The target inside of the innermost element.
    List<String> path;

    boolean declared;

    // The place of the return value of method.
    public static Spot root(final String method) {
        return new Spot(method, 0, List.of(), List.of(), true);
    }

    // The place of the goal that operand needs, when the rule of operand stands here.
    public Spot of(final Operand operand) {
        switch (operand.getPremise().getKind()) {
            case FROM:
                return new Spot(method, elements, target, path, false);
            case EACH:
                return new Spot(method, elements + 1, target, List.of(), true);
            case MEMBER:
                return member(operand.getPremise().getName());
            default:
                return new Spot(method, elements, target, path, true);
        }
    }

    @VisibleForTesting
    Spot member(final String name) {
        if (ARGUMENT.equals(name)) {
            return new Spot(method, elements, target, path, true);
        }
        final var longer = concat(path.stream(), Stream.of(name)).collect(toUnmodifiableList());
        return new Spot(method, elements, elements == 0 ? longer : target, longer, true);
    }

    @Override
    public String description() {
        final var place = target.isEmpty() ? "the return value" : "the target '" + join(".", target) + "'";
        return "an element of ".repeat(elements) + place + " in " + method;
    }

    @Override
    public boolean isDeclared() {
        return declared;
    }

    @Override
    public boolean isElement() {
        return elements > 0;
    }

    public String label() {
        return "tgt[" + join(".", path) + "]";
    }
}
