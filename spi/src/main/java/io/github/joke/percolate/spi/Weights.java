package io.github.joke.percolate.spi;

import lombok.experimental.UtilityClass;

/**
 * The usual weights of an {@link OperationSpec}. The lowest sum of a route wins, and two equal routes are a compile
 * error. One step weighs 1000, so there is room for a weight between two constants.
 */
@SuppressWarnings("PMD.DataClass") // a pure constant roster; the heuristic does not apply to a UtilityClass
@UtilityClass
public class Weights {

    /** An Operation that does not convert its value. */
    public static final int NOOP = 0;

    /** One conversion step. */
    public static final int STEP = 1000;

    /**
     * The smallest useful difference between two weights. Add it to the worse one of two routes that need the same
     * number of steps. It is so small that the shorter route always wins.
     */
    public static final int TIE_BREAK = 10;

    /** A call of a method that the author wrote. It wins over one built-in conversion step. */
    public static final int METHOD = STEP - TIE_BREAK;

    public static final int STEP_GETTER = STEP;
    public static final int STEP_METHOD = 2 * STEP;
    public static final int STEP_FIELD = 3 * STEP;
    public static final int COPY = 2 * STEP;
    public static final int CONTAINER = 2 * STEP;
    public static final int EXPENSIVE = 3 * STEP;
}
