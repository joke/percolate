package io.github.joke.percolate.processor;

import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.ExpansionStrategy;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.annotation.processing.Messager;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.processor.ProcessorOptions.CLASSES_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.DEBUG_GRAPHS;
import static io.github.joke.percolate.processor.ProcessorOptions.DOC_TAGS;
import static io.github.joke.percolate.processor.ProcessorOptions.HELPERS_STATIC;
import static io.github.joke.percolate.processor.ProcessorOptions.HELPERS_VISIBILITY;
import static io.github.joke.percolate.processor.ProcessorOptions.LOCALS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.LOCALS_VAR;
import static io.github.joke.percolate.processor.ProcessorOptions.METHODS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.NULLNESS_DEFAULT;
import static io.github.joke.percolate.processor.ProcessorOptions.NULLNESS_UNREADABLE;
import static io.github.joke.percolate.processor.ProcessorOptions.PARAMETERS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.UNMAPPED_SOURCE;
import static io.github.joke.percolate.processor.ProcessorOptions.UNMAPPED_TARGET;
import static io.github.joke.percolate.spi.CompilerOption.oneOf;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.Stream.concat;
import static javax.tools.Diagnostic.Kind.ERROR;

// The values of the options, checked once for each compilation: a value that an option does not take is an error, so
// a spelling mistake never selects a default. The processor checks its own options, and each strategy says which
// options it reads and what they take.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class OptionCheck {

    private final List<ExpansionStrategy> strategies;
    private final Messager messager;

    // The options that strategies declare.
    @VisibleForTesting
    Set<String> strategyOptions() {
        return declared().map(CompilerOption::getName).collect(toUnmodifiableSet());
    }

    @VisibleForTesting
    void check(final Map<String, String> options) {
        concat(own(), declared())
                .filter(option -> options.containsKey(option.getName()))
                .filter(option -> !option.accepts(options.get(option.getName())))
                .map(option -> problem(option, options.get(option.getName())))
                .distinct()
                .forEach(problem -> messager.printMessage(ERROR, problem));
    }

    @VisibleForTesting
    String problem(final CompilerOption option, final @Nullable String value) {
        final var given = value == null ? "no value" : "the value '" + value + "'";
        return "the option " + option.getName() + " has " + given + ". It takes " + option.getValues();
    }

    @VisibleForTesting
    Stream<CompilerOption> declared() {
        return strategies.stream().flatMap(ExpansionStrategy::options);
    }

    // The options that the engine reads itself. An unknown component model is an error where the class is made.
    @VisibleForTesting
    Stream<CompilerOption> own() {
        return concat(
                Stream.of(
                                DEBUG_GRAPHS,
                                LOCALS_FINAL,
                                LOCALS_VAR,
                                PARAMETERS_FINAL,
                                METHODS_FINAL,
                                CLASSES_FINAL,
                                DOC_TAGS,
                                HELPERS_STATIC)
                        .map(CompilerOption::flag),
                Stream.of(
                        oneOf(NULLNESS_DEFAULT, "nonnull", "nullable"),
                        oneOf(NULLNESS_UNREADABLE, "error", "ignore"),
                        oneOf(HELPERS_VISIBILITY, "private", "package", "protected", "public"),
                        oneOf(UNMAPPED_TARGET, "error", "warn", "ignore"),
                        oneOf(UNMAPPED_SOURCE, "error", "warn", "ignore")));
    }
}
