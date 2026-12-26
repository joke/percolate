package io.github.joke.percolate.spi.builtins.temporal;

import java.text.SimpleDateFormat;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// Whether a text that an author wrote is a zone or a pattern. The generated code would only find out when it runs, so
// the values are checked when they are read.
@NoArgsConstructor
public final class TemporalValues {

    public boolean isZone(final String zone) {
        return rejection(zone, ZoneId::of).isEmpty();
    }

    // Why java.time.format.DateTimeFormatter does not take pattern, or empty if it does.
    public Optional<String> timeFormatterProblem(final String pattern) {
        return rejection(pattern, DateTimeFormatter::ofPattern)
                .map(wrong -> problem(pattern, "java.time.format.DateTimeFormatter", wrong));
    }

    // Why java.text.SimpleDateFormat does not take pattern, or empty if it does.
    public Optional<String> dateFormatProblem(final String pattern) {
        return rejection(pattern, SimpleDateFormat::new)
                .map(wrong -> problem(pattern, "java.text.SimpleDateFormat", wrong));
    }

    // What the parser threw for a text that it does not take.
    @VisibleForTesting
    Optional<RuntimeException> rejection(final String text, final Parser parser) {
        try {
            parser.parse(text);
            return Optional.empty();
        } catch (final DateTimeException | IllegalArgumentException wrong) {
            return Optional.of(wrong);
        }
    }

    @VisibleForTesting
    String problem(final String pattern, final String formatter, final RuntimeException wrong) {
        return "format \"" + pattern + "\" is not a pattern of " + formatter + ": " + wrong.getMessage();
    }

    // Not a java.util.function type: only the exception is of interest, and the value is dropped.
    interface Parser {
        Object parse(String text);
    }
}
