package io.github.joke.percolate.spi.builtins.temporal;

import java.text.SimpleDateFormat;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Locale.ROOT;
import static java.util.Objects.requireNonNull;

// Whether a text that an author wrote is a zone or a pattern. The generated code would only find out when it runs, so
// the values are checked when they are read.
@NoArgsConstructor
public final class TemporalValues {

    public boolean isZone(final String zone) {
        try {
            requireNonNull(ZoneId.of(zone));
            return true;
        } catch (final DateTimeException unknown) {
            return false;
        }
    }

    // Why java.time.format.DateTimeFormatter does not take pattern, or empty if it does.
    public Optional<String> timeFormatterProblem(final String pattern) {
        try {
            requireNonNull(DateTimeFormatter.ofPattern(pattern));
            return Optional.empty();
        } catch (final IllegalArgumentException wrong) {
            return Optional.of(problem(pattern, "java.time.format.DateTimeFormatter", wrong));
        }
    }

    // Why java.text.SimpleDateFormat does not take pattern, or empty if it does.
    public Optional<String> dateFormatProblem(final String pattern) {
        try {
            new SimpleDateFormat(pattern, ROOT).setLenient(false);
            return Optional.empty();
        } catch (final IllegalArgumentException wrong) {
            return Optional.of(problem(pattern, "java.text.SimpleDateFormat", wrong));
        }
    }

    @VisibleForTesting
    String problem(final String pattern, final String formatter, final RuntimeException wrong) {
        return "format \"" + pattern + "\" is not a pattern of " + formatter + ": " + wrong.getMessage();
    }
}
