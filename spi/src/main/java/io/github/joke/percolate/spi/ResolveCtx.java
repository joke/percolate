package io.github.joke.percolate.spi;

import io.github.joke.percolate.spi.method.CallableMethods;
import io.github.joke.percolate.spi.type.MemberQuestions;
import java.util.Optional;

/**
 * The questions about types, members and extensions. Each question about a type takes a {@code TypeUse}, so an
 * extension does not need the compiler itself, and a test of an extension can replace this interface with a mock.
 */
public interface ResolveCtx extends MemberQuestions, ExtensionQuestions {
    /** The methods of the mapper and of its used types that the generated class can call. */
    CallableMethods callableMethods();

    /**
     * The raw value declared for the {@code -A}-supplied processor option {@code key}, else empty when the option is
     * unset. A strategy reads its own option with the full name, such as {@code percolate.switch.style}, and parses the
     * raw value itself.
     */
    Optional<String> option(String key);
}
