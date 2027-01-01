package io.github.joke.percolate.spi;

import io.github.joke.percolate.spi.conversion.Rule;
import lombok.experimental.UtilityClass;

/**
 * The usual weights of a {@link Rule}. A weight compares conversions of plain values and accessors: the lowest sum of a
 * route wins, and two equal routes are a compile error. One step weighs 1000. Which {@link Rule.Kind kind} of a rule is
 * used at all does not depend on its weight.
 */
@SuppressWarnings("PMD.DataClass") // a pure constant roster; the heuristic does not apply to a UtilityClass
@UtilityClass
public class Weights {

    /** A rule that does not convert its value. */
    public static final int NOOP = 0;

    /** One conversion step. */
    public static final int STEP = 1000;

    /**
     * The smallest useful difference between two weights. Add it to the worse one of two routes that need the same
     * number of steps. It is so small that the shorter route always wins.
     */
    public static final int TIE_BREAK = 10;

    public static final int STEP_GETTER = STEP;
    public static final int STEP_METHOD = 2 * STEP;
    public static final int STEP_FIELD = 3 * STEP;
    public static final int EXPENSIVE = 3 * STEP;

    /**
     * A conversion that is used only if no route through methods of the author exists. It weighs more than every usual
     * chain: thirty steps. {@link #EXPENSIVE} is not enough for this, because a chain of two methods and an unboxing
     * costs as much.
     */
    public static final int LAST_RESORT = 30 * STEP;
}
