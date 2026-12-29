package io.github.joke.percolate.spi;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.lang.model.type.TypeMirror;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Value;

import static io.github.joke.percolate.spi.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.Rule.Kind.CONVERT;
import static io.github.joke.percolate.spi.Rule.statements;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;
import static lombok.AccessLevel.NONE;
import static lombok.AccessLevel.PRIVATE;

/**
 * One step from at most one value to the target of a goal. A factory says which input the step has, and each factory
 * makes it non-null. The weight is {@link Weights#STEP} until {@link #weighing} states a different one.
 *
 * <p>The label is the name of the step in an error. {@code percolate} renders it, and does not read it.
 */
@Value
@AllArgsConstructor(access = PRIVATE)
@EqualsAndHashCode(callSuper = false)
public class ConversionStep extends ConversionAnswer {

    @Getter(NONE)
    Rule rule;

    /** A step from a value of {@code type}, which percolate makes from the source. */
    public static ConversionStep from(final TypeMirror type, final String label, final OperationCodegen code) {
        return new ConversionStep(Rule.of(CONVERT, label, STEP, code, Premise.from(nonNull(type))));
    }

    /** A step from the source of the goal as it is. */
    public static ConversionStep ofSource(final TypeUse source, final String label, final OperationCodegen code) {
        return new ConversionStep(Rule.of(CONVERT, label, STEP, code, Premise.source(source.withNullness(NON_NULL))));
    }

    /** A step from the source of the goal as it is, with statements that give the result. */
    public static ConversionStep ofSource(final TypeUse source, final String label, final BodyCodegen code) {
        return new ConversionStep(
                statements(CONVERT, label, STEP, code, Premise.source(source.withNullness(NON_NULL))));
    }

    /** A step without an input, for a value that the author wrote. */
    public static ConversionStep constant(final String label, final OperationCodegen code) {
        return new ConversionStep(Rule.of(CONVERT, label, STEP, code));
    }

    /** This step with a different weight, see {@link Weights}. */
    public ConversionStep weighing(final int weight) {
        return new ConversionStep(rule.withWeight(weight));
    }

    /** This step, which can throw for a valid value if {@code partial}. A total route wins over each partial one. */
    public ConversionStep asPartial(final boolean partial) {
        return new ConversionStep(rule.withPartial(partial));
    }

    /** This step with the options of the goal that it uses. An option that no step uses is an error. */
    public ConversionStep consuming(final Set<DirectiveInput> options) {
        return new ConversionStep(rule.withConsumed(Set.copyOf(options)));
    }

    /** This step with the members that it needs in the generated class. */
    public ConversionStep requesting(final List<MemberRequest> members) {
        return new ConversionStep(rule.withMemberRequests(List.copyOf(members)));
    }

    /** This step with one more warning, which percolate reports if the step is used. */
    public ConversionStep warning(final Function<Place, String> text) {
        return new ConversionStep(rule.warning(text));
    }

    @Override
    public void match(
            final Consumer<Rule> onRule, final Consumer<Refusal> onRefusal, final Consumer<Decline> onDecline) {
        onRule.accept(rule);
    }
}
