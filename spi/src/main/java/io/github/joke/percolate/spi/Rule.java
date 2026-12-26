package io.github.joke.percolate.spi;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Value;
import lombok.With;

import static lombok.AccessLevel.PRIVATE;

/** One step that reaches a goal if each of its premises is reached. Its result has the target type of the goal. */
@Value
@With
@AllArgsConstructor(access = PRIVATE)
@EqualsAndHashCode(callSuper = false)
public class Rule extends Answer {

    String label;
    int weight;

    /** An {@link OperationCodegen} or a {@link BodyCodegen}, or a {@link ScopeCodegen} if a premise is scoped. */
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

    public static Rule of(
            final String label, final int weight, final OperationCodegen codegen, final List<Premise> premises) {
        return create(label, weight, codegen, premises);
    }

    public static Rule of(
            final String label, final int weight, final OperationCodegen codegen, final Premise... premises) {
        return create(label, weight, codegen, List.of(premises));
    }

    public static Rule statements(
            final String label, final int weight, final BodyCodegen codegen, final Premise... premises) {
        return create(label, weight, codegen, List.of(premises));
    }

    /** A step that maps the content of {@code operand} with {@code content}, a scoped premise. */
    public static Rule mapping(
            final String label,
            final int weight,
            final ScopeCodegen codegen,
            final Premise operand,
            final Premise content) {
        return create(label, weight, codegen, List.of(operand, content));
    }

    @Override
    public void match(final Consumer<Rule> onRule, final Consumer<Refusal> onRefusal) {
        onRule.accept(this);
    }

    public Rule calling(final MethodCandidate method) {
        return withCall(Optional.of(method));
    }

    public Rule returning(final TypeUse type) {
        return withResult(Optional.of(type));
    }

    private static Rule create(
            final String label, final int weight, final Codegen codegen, final List<Premise> premises) {
        return new Rule(
                label,
                weight,
                codegen,
                List.copyOf(premises),
                false,
                Optional.empty(),
                Set.of(),
                List.of(),
                Optional.empty());
    }
}
