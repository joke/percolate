package io.github.joke.percolate.spi;

import java.util.stream.Stream;
import javax.lang.model.type.TypeMirror;
import lombok.Value;
import org.jetbrains.annotations.ApiStatus.OverrideOnly;

import static io.github.joke.percolate.spi.TypeUse.nonNull;

/**
 * Base for a strategy whose steps depend only on the target type. The author supplies the input type, the label, the
 * weight and the code of each step.
 */
public abstract class Conversion implements ExpansionStrategy {

    /** The conversions that produce {@code target} from a single non-null input, or empty when none apply. */
    @OverrideOnly
    protected abstract Stream<Step> conversions(TypeMirror target, ResolveCtx ctx);

    @Override
    public final Stream<Rule> rules(final Goal goal, final ResolveCtx ctx) {
        return conversions(goal.target().getType(), ctx)
                .map(step -> Rule.of(
                        Rule.Kind.CONVERT,
                        step.getLabel(),
                        step.getWeight(),
                        step.getCodegen(),
                        Premise.from(nonNull(step.getInputType()))));
    }

    /** One non-null unary conversion producing the demanded target from {@link #getInputType()}. */
    @Value
    public static class Step {
        TypeMirror inputType;
        String label;
        int weight;
        OperationCodegen codegen;
    }
}
