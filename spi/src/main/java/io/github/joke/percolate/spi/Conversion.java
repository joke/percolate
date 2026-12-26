package io.github.joke.percolate.spi;

import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.AllArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;

import static io.github.joke.percolate.spi.TypeUse.nonNull;

/**
 * Base for a strategy whose steps depend only on the target type. The author supplies the input type, the label, the
 * weight and the code of each step, and whether the step can throw.
 */
public abstract class Conversion implements ExpansionStrategy {

    /** The conversions that produce {@code target} from a single non-null input, or empty when none apply. */
    @OverrideOnly
    protected abstract Stream<Step> conversions(TypeMirror target, ResolveCtx ctx);

    @Override
    public final Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        return conversions(goal.target().getType(), ctx).map(step -> Rule.of(
                        Rule.Kind.CONVERT,
                        step.getLabel(),
                        step.getWeight(),
                        step.getCodegen(),
                        Premise.from(nonNull(step.getInputType())))
                .withPartial(step.isPartial()));
    }

    /** One non-null unary conversion producing the demanded target from {@link #getInputType()}. */
    @Value
    @AllArgsConstructor
    public static class Step {
        TypeMirror inputType;
        String label;
        int weight;
        OperationCodegen codegen;

        /** Whether the step can throw for a value of {@link #getInputType()}. A total route wins over it. */
        boolean partial;

        /** A step that never throws. */
        public Step(final TypeMirror inputType, final String label, final int weight, final OperationCodegen codegen) {
            this(inputType, label, weight, codegen, false);
        }
    }
}
