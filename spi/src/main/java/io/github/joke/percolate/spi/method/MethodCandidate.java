package io.github.joke.percolate.spi.method;

import io.github.joke.percolate.spi.type.TypeUse;
import java.util.List;
import java.util.Optional;
import lombok.Value;

/**
 * A method that the generated class can call, with its parameters in the order of the declaration and its result. A type
 * can inherit the method two times, so a strategy reads these values and not a declaration of the method.
 */
@Value
public class MethodCandidate {
    ResolvedMethod method;
    Receiver receiver;
    List<CallParameter> parameters;

    /** The type of the result, with its nullness and its marks for modifiability. */
    TypeUse result;

    /** Why the names of the parameters cannot be used, as a text for an error, or empty if they can. */
    Optional<String> unnamed;
}
