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

    private static final String ELEMENT = "element";

    String method;

    // What the goal is inside of, from the outside to the inside: each part is the name of an EACH premise.
    List<String> parts;

    // The target that contains the parts, or the target itself.
    List<String> target;

    // The target inside of the innermost element.
    List<String> path;

    boolean declared;

    // The place of the return value of method.
    public static Spot root(final String method) {
        return new Spot(method, List.of(), List.of(), List.of(), true);
    }

    // The place of the goal that operand needs, when the rule of operand stands here.
    public Spot of(final Operand operand) {
        switch (operand.getPremise().getKind()) {
            case FROM:
                return new Spot(method, parts, target, path, false);
            case EACH:
                return part(operand.getPremise().getName());
            case MEMBER:
                return member(operand.getPremise().getName());
            default:
                return new Spot(method, parts, target, path, true);
        }
    }

    @VisibleForTesting
    Spot member(final String name) {
        if (ARGUMENT.equals(name)) {
            return new Spot(method, parts, target, path, true);
        }
        final var longer = concat(path.stream(), Stream.of(name)).collect(toUnmodifiableList());
        return new Spot(method, parts, parts.isEmpty() ? longer : target, longer, true);
    }

    @VisibleForTesting
    Spot part(final String name) {
        final var longer = concat(parts.stream(), Stream.of(name)).collect(toUnmodifiableList());
        return new Spot(method, longer, target, List.of(), true);
    }

    // The target of the goal in words, such as "a value of an element of the target 'groups'".
    public String what() {
        final var text =
                new StringBuilder(target.isEmpty() ? "the return value" : "the target '" + join(".", target) + "'");
        parts.forEach(part -> text.insert(0, article(part)));
        return text.toString();
    }

    @VisibleForTesting
    String article(final String part) {
        return ELEMENT.equals(part) ? "an element of " : "a " + part + " of ";
    }

    @Override
    public String description() {
        return what() + " in " + method;
    }

    @Override
    public boolean isDeclared() {
        return declared;
    }

    @Override
    public boolean isElement() {
        return !parts.isEmpty();
    }

    public String label() {
        return "tgt[" + join(".", path) + "]";
    }
}
