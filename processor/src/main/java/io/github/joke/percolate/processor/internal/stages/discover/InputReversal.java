package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.directive.Reversal;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.String.join;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// What the options of one target of the first method become at a target of the reverse, as each option states itself.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class InputReversal {

    private final TargetPaths paths;

    // The options of the binding at the target. An option of the argument of a default is one of them, if the target
    // does not have it too.
    @VisibleForTesting
    List<DirectiveInput> of(final MethodDirectives directives, final List<String> target) {
        final var direct = at(directives, target);
        final var argument = at(directives, paths.argument(target)).stream()
                .filter(input -> direct.stream().noneMatch(found -> isSame(found, input.getKey(), input.getSlot())));
        return concat(direct.stream(), argument).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    List<DirectiveInput> at(final MethodDirectives directives, final List<String> target) {
        return directives.getInputsByTarget().getOrDefault(join(".", target), List.of());
    }

    @VisibleForTesting
    boolean isSame(final DirectiveInput input, final String key, final String slot) {
        return input.getKey().equals(key) && input.getSlot().equals(slot);
    }

    // Adds what the options of the first target become at the derived one.
    @VisibleForTesting
    void reverse(final Reversed reversed, final List<String> first, final List<String> target, final Derived derived) {
        of(reversed.getFirst(), first).forEach(input -> input.getReversal()
                .ifPresentOrElse(
                        reversal -> state(reversed, input, reversal, target, derived),
                        () -> unstated(reversed, input, target, derived)));
    }

    // An option without a statement can only be declared by the author.
    @VisibleForTesting
    void unstated(
            final Reversed reversed, final DirectiveInput input, final List<String> target, final Derived derived) {
        if (!isOwn(reversed, target, input.getKey(), input.getSlot())) {
            derived.getErrors()
                    .add("the option '" + input.getKey() + "' of " + reversed.firstName() + " has no reverse. Add an"
                            + " own declaration for " + named(input.getSlot(), target) + " to this method");
        }
    }

    @VisibleForTesting
    void state(
            final Reversed reversed,
            final DirectiveInput input,
            final Reversal reversal,
            final List<String> target,
            final Derived derived) {
        final var replacement = reversal.getReplacement();
        final var key = replacement.map(DirectiveInput::getKey).orElseGet(input::getKey);
        if (isOwn(reversed, target, key, reversal.getSlot())) {
            return;
        }
        reversal.getRefusal().ifPresent(reason -> derived.getErrors()
                .add("the option '" + input.getKey() + "' of " + reversed.firstName() + " has no reverse: " + reason));
        replacement.ifPresent(found ->
                derived.getInputs().add(new DerivedInput(join(".", target), found.withSubject(reversed.getSubject()))));
    }

    @VisibleForTesting
    boolean isOwn(final Reversed reversed, final List<String> target, final String key, final String slot) {
        return at(reversed.getOwn(), target).stream().anyMatch(input -> isSame(input, key, slot));
    }

    @VisibleForTesting
    String named(final String slot, final List<String> target) {
        return slot.isEmpty() ? paths.described(target) : "'" + slot + "'";
    }

    // Two derived options that one target can only have one time, such as two entries for one constant.
    @VisibleForTesting
    void refuseRepeated(final Reversed reversed, final Derived derived) {
        derived.getInputs().stream()
                .collect(groupingBy(
                        option -> List.of(
                                option.getTarget(),
                                option.getInput().getKey(),
                                option.getInput().getSlot()),
                        LinkedHashMap::new,
                        toUnmodifiableList()))
                .values()
                .stream()
                .filter(same -> same.stream().skip(1).findAny().isPresent())
                .forEach(same -> derived.getErrors()
                        .add(repeated(
                                reversed,
                                same.get(0).getInput(),
                                List.of(same.get(0).getTarget().split("\\.", -1)))));
    }

    @VisibleForTesting
    String repeated(final Reversed reversed, final DirectiveInput input, final List<String> target) {
        final var named = named(input.getSlot(), target);
        return "two options '" + input.getKey() + "' of " + reversed.firstName() + " give " + named
                + " in this direction. Add an own '" + input.getKey() + "' for " + named + " to this method";
    }
}
