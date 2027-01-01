package io.github.joke.percolate.spi;

import io.github.joke.percolate.spi.method.CallableMethods;
import io.github.joke.percolate.spi.type.MemberQuestions;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Optional;

/**
 * What the engine and the strategies ask about types, members and extensions. Each question about a type takes a
 * {@link TypeUse}, so a caller does not need the compiler itself, and a test can replace this interface with a mock.
 */
public interface ResolveCtx extends MemberQuestions, ExtensionQuestions {
    /** The methods of the mapper and of its used types that the generated class can call. */
    CallableMethods callableMethods();

    /**
     * The raw value declared for the {@code -A}-supplied processor option {@code key}, else empty when the option is
     * unset. This is the <b>only</b> processor-option accessor on the seam: a strategy reads its own option by full
     * {@code percolate.*} key and parses the raw value itself, so adding a feature that consumes an option never
     * widens this interface. The engine reads no option through here and makes no code-generation or selection
     * choice from one.
     */
    Optional<String> option(String key);
}
