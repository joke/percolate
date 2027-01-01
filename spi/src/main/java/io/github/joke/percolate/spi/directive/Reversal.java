package io.github.joke.percolate.spi.directive;

import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.Value;

import static lombok.AccessLevel.PRIVATE;

/**
 * What a {@link DirectiveInput} becomes in a method that is the reverse of the method that declares it: a different
 * input, nothing, or an error. The statement applies to an option and to a branch.
 *
 * <p>Percolate cannot derive an option without such a statement, so the author has to declare it in the reverse method.
 * A reverse of a method with a branch without a statement is a compile error. A branch that the reverse method declares
 * does not replace the statement of a branch.
 */
@Value
@AllArgsConstructor(access = PRIVATE)
public class Reversal {

    /** The input of the reverse method, or empty if it has none. */
    Optional<DirectiveInput> replacement;

    /** Why the input cannot be reversed, or empty if it can. */
    Optional<String> refusal;

    /**
     * The {@link DirectiveInput#getSlot slot} of the reverse method that this statement is about. An own option of that
     * method with the same key and this slot wins over the statement. Percolate does not use it for a branch.
     */
    String slot;

    /** The reverse method gets {@code replacement}, at the position of its own declaration. */
    public static Reversal replacedBy(final DirectiveInput replacement) {
        return new Reversal(Optional.of(replacement), Optional.empty(), replacement.getSlot());
    }

    /** The reverse method gets no input. */
    public static Reversal dropped() {
        return new Reversal(Optional.empty(), Optional.empty(), "");
    }

    /**
     * The input cannot be reversed, and the error says {@code reason}. There is no error for an option if the reverse
     * method has an own option with the same key and {@code slot}.
     */
    public static Reversal refused(final String slot, final String reason) {
        return new Reversal(Optional.empty(), Optional.of(reason), slot);
    }
}
