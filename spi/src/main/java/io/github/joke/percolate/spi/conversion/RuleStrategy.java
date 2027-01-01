package io.github.joke.percolate.spi.conversion;

import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import java.util.stream.Stream;

/**
 * A strategy for rules of any kind, such as one that maps the content of a container. A conversion of one plain value
 * is a {@link Conversion}. It sees only the question, so equal questions must get equal answers.
 *
 * <p>The weight of its own rule is the only preference that a strategy can state for a conversion. The order in which
 * the strategies are asked has no effect on the plan.
 *
 * <p>Register an implementation with {@code @AutoService(Extension.class)}.
 */
public interface RuleStrategy extends Extension {

    /** How the source of {@code goal} becomes its target. */
    Stream<? extends Answer> rules(Goal goal, ResolveCtx ctx);
}
