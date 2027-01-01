package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.conversion.Place;
import java.util.List;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.conversion.Premise.Kind.FROM;
import static java.lang.String.join;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// The place of a goal in one plan, for the text of an error (design D5 of change conversion-goals). The search does not
// know it: a goal can have more places than one.
@Value
@AllArgsConstructor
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

    // The parameter of a named method that gets its value here, or empty.
    String argument;

    public Spot(
            final String method,
            final List<String> parts,
            final List<String> target,
            final List<String> path,
            final boolean declared) {
        this(method, parts, target, path, declared, "");
    }

    // The place of the return value of method.
    public static Spot root(final String method) {
        return new Spot(method, List.of(), List.of(), List.of(), true);
    }

    // The place of the goal that operand needs, when the rule of operand stands here.
    public Spot of(final Operand operand) {
        final var premise = operand.getPremise();
        switch (premise.getKind()) {
            case INPUT:
                return new Spot(method, parts, target, path, true, premise.getName());
            case EACH:
                return part(premise.getName());
            case MEMBER:
                return member(premise.getName());
            default:
                // A step from the value at this place is no declaration of the author.
                return new Spot(method, parts, target, path, premise.getKind() != FROM, argument);
        }
    }

    @VisibleForTesting
    Spot member(final String name) {
        if (ARGUMENT.equals(name)) {
            return new Spot(method, parts, target, path, true, argument);
        }
        final var longer = concat(path.stream(), Stream.of(name)).collect(toUnmodifiableList());
        return new Spot(method, parts, parts.isEmpty() ? longer : target, longer, true, argument);
    }

    @VisibleForTesting
    Spot part(final String name) {
        final var longer = concat(parts.stream(), Stream.of(name)).collect(toUnmodifiableList());
        return new Spot(method, longer, target, List.of(), true, argument);
    }

    // The target of the goal in words, such as "a value of an element of the target 'groups'".
    public String what() {
        final var text =
                new StringBuilder(target.isEmpty() ? "the return value" : "the target '" + join(".", target) + "'");
        if (!argument.isEmpty()) {
            text.insert(0, "the argument '" + argument + "' of ");
        }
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
        // No author declared the value of an argument, so that it has no default, as an element has none.
        return !parts.isEmpty() || !argument.isEmpty();
    }

    public String label() {
        return "tgt[" + join(".", path) + "]";
    }
}
