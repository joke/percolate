package io.github.joke.percolate.spi.conversion;

import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.code.MemberRequest;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.method.MethodCandidate;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Value;
import lombok.With;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;
import static lombok.AccessLevel.PRIVATE;

/** One step that reaches a goal if each of its premises is reached. Its result has the target type of the goal. */
@Value
@With
@AllArgsConstructor(access = PRIVATE)
@EqualsAndHashCode(callSuper = false)
public class Rule extends Answer {

    /** What a step does with the value. The kind, and not the weight, decides which steps a goal can use. */
    public enum Kind {
        /** Uses the value as it is. */
        USE,
        /** Copies a container with its content. */
        COPY,
        /** Calls a method of the mapper or of a used type. */
        CALL,
        /** Maps a value that can be absent, and keeps the absence. */
        PRESENT,
        /** Maps each element of a sequence. */
        EACH,
        /** Puts one value into a container. */
        WRAP,
        /** Converts one plain value into another one. */
        CONVERT,
        /** Makes the target from its declaration: an assembly, or a default. */
        BUILD,
        /** Selects the mapping by the subtype of the value. Only a goal with declared branches uses it. */
        BRANCH
    }

    Kind kind;

    String label;
    int weight;

    /** The code of the step. Its {@link Codegen#form()} says what it gives. */
    Codegen codegen;

    List<Premise> premises;

    /** Whether the step can throw for a valid value. A total route wins over each partial one. */
    boolean partial;

    Optional<MethodCandidate> call;

    /** The options of the goal that this step uses. An option that no step uses is an error. */
    Set<DirectiveInput> consumed;

    List<MemberRequest> memberRequests;

    /**
     * The type of the value that the step gives, if it can differ from the target of the goal. The engine refuses the
     * step if this value does not fit the target.
     */
    Optional<TypeUse> result;

    /**
     * The warnings of the step, each as a function from its place to its text. percolate reports them only if the step
     * is a part of the plan of a generated method.
     */
    List<Function<Place, String>> warnings;

    /** A rule. The names of its premises must be different, so that {@code codegen} can read each one. */
    public static Rule of(
            final Kind kind,
            final String label,
            final int weight,
            final Codegen codegen,
            final List<Premise> premises) {
        return create(kind, label, weight, codegen, premises);
    }

    public static Rule of(
            final Kind kind, final String label, final int weight, final Codegen codegen, final Premise... premises) {
        return create(kind, label, weight, codegen, List.of(premises));
    }

    @Override
    public void match(
            final Consumer<Rule> onRule, final Consumer<Refusal> onRefusal, final Consumer<Decline> onDecline) {
        onRule.accept(this);
    }

    public Rule calling(final MethodCandidate method) {
        return withCall(Optional.of(method));
    }

    public Rule returning(final TypeUse type) {
        return withResult(Optional.of(type));
    }

    /** This step with one more warning, which percolate reports if the step is used. */
    public Rule warning(final Function<Place, String> text) {
        return withWarnings(concat(warnings.stream(), Stream.of(text)).collect(toUnmodifiableList()));
    }

    private static Rule create(
            final Kind kind,
            final String label,
            final int weight,
            final Codegen codegen,
            final List<Premise> premises) {
        final var names = new HashSet<String>();
        for (final var premise : premises) {
            if (!names.add(premise.getName())) {
                throw new IllegalArgumentException(
                        "the rule '" + label + "' has two premises with the name '" + premise.getName() + "'");
            }
        }
        return new Rule(
                kind,
                label,
                weight,
                codegen,
                List.copyOf(premises),
                false,
                Optional.empty(),
                Set.of(),
                List.of(),
                Optional.empty(),
                List.of());
    }
}
