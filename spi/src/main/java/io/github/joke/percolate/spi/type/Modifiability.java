package io.github.joke.percolate.spi.type;

/**
 * Whether a collection or a map can be changed, as the use of its type says it. An author states it with an annotation
 * that has one of the names which percolate knows, such as {@code Unmodifiable}.
 */
public enum Modifiability {

    /** The value can be changed. This is what a use without a mark says. */
    MODIFIABLE,

    /** The value refuses each change. */
    UNMODIFIABLE,

    /** The value refuses a change, but its content can change, because it shows the content of another value. */
    VIEW;

    /**
     * Whether a source with this mark can feed a target with the mark {@code target} as it is: the source refuses each
     * change and its content stays, and the target does not ask for a value that can be changed.
     */
    public boolean passesOn(final Modifiability target) {
        return this == UNMODIFIABLE && target != MODIFIABLE;
    }

    /** Whether a part with this mark needs no mapping of its own for a part with the mark {@code target}. */
    public boolean agreesWith(final Modifiability target) {
        return (this == MODIFIABLE && target == MODIFIABLE) || passesOn(target);
    }
}
