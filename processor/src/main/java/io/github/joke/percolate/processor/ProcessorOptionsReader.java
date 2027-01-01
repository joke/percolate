package io.github.joke.percolate.processor;

import io.github.joke.percolate.processor.model.UnmappedLevels;
import io.github.joke.percolate.spi.directive.UnmappedLevel;
import io.github.joke.percolate.spi.type.Nullability;
import jakarta.inject.Inject;
import java.util.Map;
import java.util.Set;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.MemberVisibility.PRIVATE;
import static io.github.joke.percolate.processor.ProcessorOptions.CLASSES_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.COMPONENT_MODEL;
import static io.github.joke.percolate.processor.ProcessorOptions.DEBUG_GRAPHS;
import static io.github.joke.percolate.processor.ProcessorOptions.DOC_TAGS;
import static io.github.joke.percolate.processor.ProcessorOptions.HELPERS_STATIC;
import static io.github.joke.percolate.processor.ProcessorOptions.HELPERS_VISIBILITY;
import static io.github.joke.percolate.processor.ProcessorOptions.LOCALS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.LOCALS_VAR;
import static io.github.joke.percolate.processor.ProcessorOptions.METHODS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.NONNULL_ANNOTATIONS;
import static io.github.joke.percolate.processor.ProcessorOptions.NULLABLE_ANNOTATIONS;
import static io.github.joke.percolate.processor.ProcessorOptions.NULLNESS_DEFAULT;
import static io.github.joke.percolate.processor.ProcessorOptions.NULLNESS_UNREADABLE;
import static io.github.joke.percolate.processor.ProcessorOptions.PARAMETERS_FINAL;
import static io.github.joke.percolate.processor.ProcessorOptions.UNMAPPED_SOURCE;
import static io.github.joke.percolate.processor.ProcessorOptions.UNMAPPED_TARGET;
import static io.github.joke.percolate.processor.model.UnmappedLevels.DEFAULTS;
import static io.github.joke.percolate.spi.type.Nullability.NON_NULL;
import static io.github.joke.percolate.spi.type.Nullability.NULLABLE;
import static java.util.Arrays.stream;
import static java.util.Locale.ROOT;
import static java.util.Objects.requireNonNullElse;
import static java.util.stream.Collectors.toUnmodifiableMap;
import static java.util.stream.Collectors.toUnmodifiableSet;

// Reads the raw -A option map into a ProcessorOptions. Split out of that value type by change tighten-
// testability-conventions (design D2): the parsing decisions — a missing flag defaulting to false, an empty
// annotation list meaning "none declared" rather than one empty name — are the part worth testing, and as
// statics on the value type they could not be intercepted. ProcessorOptions is left as plain data.
//
// It parses only the options an engine-internal consumer reads (change add-builder-assembly). A strategy-consumed
// option — time.zone, switch.style — gets no typed field: it travels in the raw map and
// is parsed once, by the strategy that owns its meaning, reached through ResolveCtx.option(key).
@NoArgsConstructor(onConstructor_ = @Inject)
public class ProcessorOptionsReader {

    public ProcessorOptions from(final Map<String, String> options) {
        return ProcessorOptions.builder()
                .debugGraphs(flag(options, DEBUG_GRAPHS))
                .nullness(nullness(options))
                .localsFinal(flag(options, LOCALS_FINAL))
                .localsVar(flag(options, LOCALS_VAR))
                .parametersFinal(flag(options, PARAMETERS_FINAL))
                .methodsFinal(flag(options, METHODS_FINAL))
                .classesFinal(flag(options, CLASSES_FINAL))
                .docTags(flag(options, DOC_TAGS))
                .raw(withValues(options))
                .build();
    }

    // javac hands an option with an empty value (-Akey=) over as null, which the immutable raw map cannot hold.
    @VisibleForTesting
    Map<String, String> withValues(final Map<String, String> options) {
        return options.entrySet().stream()
                .filter(option -> option.getValue() != null)
                .collect(toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    // The comma-separated additional annotations of key, empty segments dropped so a trailing comma is harmless.
    @VisibleForTesting
    Set<String> annotations(final Map<String, String> options, final String key) {
        final var raw = options.get(key);
        if (raw == null || raw.isEmpty()) {
            return Set.of();
        }
        return stream(raw.split(",")).filter(segment -> !segment.isEmpty()).collect(toUnmodifiableSet());
    }

    @VisibleForTesting
    NullnessOptions nullness(final Map<String, String> options) {
        return new NullnessOptions(
                annotations(options, NULLABLE_ANNOTATIONS),
                annotations(options, NONNULL_ANNOTATIONS),
                nullnessDefault(options),
                ignoreUnreadable(options));
    }

    // The meaning of unspecified nullness. Only the value nullable selects it, so a spelling mistake never hides a
    // null.
    @VisibleForTesting
    Nullability nullnessDefault(final Map<String, String> options) {
        return "nullable".equalsIgnoreCase(options.get(NULLNESS_DEFAULT)) ? NULLABLE : NON_NULL;
    }

    // Only the value ignore switches the error off, so a spelling mistake never hides a null.
    @VisibleForTesting
    boolean ignoreUnreadable(final Map<String, String> options) {
        return "ignore".equalsIgnoreCase(options.get(NULLNESS_UNREADABLE));
    }

    /**
     * The modifier policy for every strategy-requested class member. It is provided to the generate stage on its
     * own rather than as a {@link ProcessorOptions} field, because that stage needs the style and nothing else —
     * the parse still lives here, so exactly one parser exists per option.
     */
    public HelperStyle helperStyle(final Map<String, String> options) {
        return new HelperStyle(helpersVisibility(options), flagDefaultingOn(options, HELPERS_STATIC));
    }

    /**
     * The component model token, {@code default} when the option is absent or empty. An unknown token is returned
     * as it is, because the class generation reports it. Like {@link #helperStyle}, it is provided on its own.
     */
    public String componentModel(final Map<String, String> options) {
        final var wanted =
                requireNonNullElse(options.get(COMPONENT_MODEL), "").strip().toLowerCase(ROOT);
        return wanted.isEmpty() ? "default" : wanted;
    }

    /**
     * The levels for unmapped properties that the options select. It is provided on its own, like
     * {@link #helperStyle}: only the discovery of the declarations reads it.
     */
    public UnmappedLevels unmappedLevels(final Map<String, String> options) {
        return new UnmappedLevels(
                level(options, UNMAPPED_TARGET, DEFAULTS.getTarget()),
                level(options, UNMAPPED_SOURCE, DEFAULTS.getSource()));
    }

    // The level of key in upper or lower case, or the fallback if the option is absent or empty. The validation of the
    // options reports an unknown value, so the fallback only lets the round continue.
    @VisibleForTesting
    UnmappedLevel level(final Map<String, String> options, final String key, final UnmappedLevel fallback) {
        final var wanted = requireNonNullElse(options.get(key), "");
        return stream(UnmappedLevel.values())
                .filter(candidate -> candidate.name().equalsIgnoreCase(wanted))
                .findFirst()
                .orElse(fallback);
    }

    // The helper-member visibility, private when absent or empty. The validation of the options reports an unknown
    // value, so the fallback only lets the round continue.
    @VisibleForTesting
    MemberVisibility helpersVisibility(final Map<String, String> options) {
        final var wanted =
                requireNonNullElse(options.get(HELPERS_VISIBILITY), "").toLowerCase(ROOT);
        return stream(MemberVisibility.values())
                .filter(candidate -> candidate.token().equals(wanted))
                .findFirst()
                .orElse(PRIVATE);
    }

    // A flag whose absence means on, unlike every flag() option, whose absence means off.
    @VisibleForTesting
    boolean flagDefaultingOn(final Map<String, String> options, final String key) {
        return "true".equalsIgnoreCase(options.getOrDefault(key, "true"));
    }

    @VisibleForTesting
    boolean flag(final Map<String, String> options, final String key) {
        return "true".equalsIgnoreCase(options.getOrDefault(key, "false"));
    }
}
