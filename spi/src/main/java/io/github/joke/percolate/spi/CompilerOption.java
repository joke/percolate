package io.github.joke.percolate.spi;

import java.util.List;
import java.util.function.Predicate;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jspecify.annotations.Nullable;

import static java.lang.String.join;
import static lombok.AccessLevel.NONE;
import static lombok.AccessLevel.PRIVATE;

/**
 * A compiler option ({@code -Aname=value}) and the values that it takes. An {@link Extension} declares each option that it
 * reads with {@link ResolveCtx#option}: the compiler then knows the option, and a value that the option does not take is an
 * error of the compilation.
 */
@Value
@RequiredArgsConstructor(access = PRIVATE)
public class CompilerOption {

    String name;

    /** The values that the option takes, as a sentence says them: {@code true or false}. */
    String values;

    @Getter(NONE)
    Predicate<String> accepted;

    /** An option that takes each text. */
    public static CompilerOption anyValue(final String name) {
        return new CompilerOption(name, "each text", value -> true);
    }

    /** An option with the values {@code true} and {@code false}, in upper or lower case. */
    public static CompilerOption flag(final String name) {
        return new CompilerOption(
                name, "true or false", value -> "true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value));
    }

    /** An option with a fixed list of values, in upper or lower case. An empty value is equal to an absent option. */
    public static CompilerOption oneOf(final String name, final String... values) {
        final var listed = List.of(values);
        final var last = listed.size() - 1;
        return new CompilerOption(
                name,
                join(", ", listed.subList(0, last)) + " or " + listed.get(last),
                value -> value.isEmpty() || listed.stream().anyMatch(value::equalsIgnoreCase));
    }

    /** An option whose values {@code accepted} decides. An empty value is equal to an absent option. */
    public static CompilerOption checked(final String name, final String values, final Predicate<String> accepted) {
        return new CompilerOption(name, values, value -> value.isEmpty() || accepted.test(value));
    }

    /** Whether the option takes {@code value}, which is {@code null} if the compiler got only the name. */
    public boolean accepts(final @Nullable String value) {
        return accepted.test(value == null ? "" : value);
    }
}
