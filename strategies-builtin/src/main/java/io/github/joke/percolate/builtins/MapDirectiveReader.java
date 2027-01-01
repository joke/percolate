package io.github.joke.percolate.builtins;

import com.google.auto.service.AutoService;
import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.Map;
import io.github.joke.percolate.builtins.temporal.TemporalValues;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import io.github.joke.percolate.spi.directive.Reversal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.ExecutableElement;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.AnnotationEntries.entriesOf;
import static io.github.joke.percolate.builtins.AnnotationEntries.pathOf;
import static io.github.joke.percolate.builtins.AnnotationEntries.writtenMembers;
import static io.github.joke.percolate.spi.conversion.Goal.ARGUMENT;
import static io.github.joke.percolate.spi.directive.DirectiveInput.scalar;
import static io.github.joke.percolate.spi.directive.Reversal.dropped;
import static io.github.joke.percolate.spi.directive.Reversal.replacedBy;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Reads a method's @Map/@MapList declarations into DirectiveSink calls (design D4/D7 of change decouple-engine-
// from-strategy-semantics): target is always written, while source, constant, defaultValue, format and zone
// become an open input only when actually written — AnnotationMirror.getElementValues() decides presence, so an
// empty string is present, not absent.
//
// @Map's own shape rules — source XOR constant, and defaultValue requires a source — are enforced here, the
// annotation's own reader, rather than by the core: a violation declines to bind (so the path is never
// assembled as a real binding) and rejects the declaration with a positioned reason the core reports verbatim,
// without ever learning @Map's vocabulary.
//
// It is a rejection and not a refusal of a rule: a refusal is heard only if a strategy answers a goal, and a wrong
// declaration often leaves nothing to answer. The violation would then be hidden behind a general "no plan" line.
@CoverageIgnore
@AutoService(Extension.class)
@NoArgsConstructor
public final class MapDirectiveReader implements DirectiveReader {

    private static final String TARGET = "target";
    private static final String SOURCE = "source";
    private static final String CONSTANT = "constant";
    private static final String USING = "using";
    private static final String DEFAULT_VALUE = "defaultValue";
    private static final String FORMAT = "format";
    private static final String ZONE = "zone";
    private static final List<String> OPTIONAL_MEMBERS = List.of(CONSTANT, DEFAULT_VALUE, FORMAT, ZONE);

    private static final List<String> SOURCE_OPTIONS = List.of(DEFAULT_VALUE, FORMAT, ZONE);

    private final TemporalValues values = new TemporalValues();

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        entriesOf(Map.class, method).forEach(mirror -> readEntry(method, mirror, sink));
    }

    @VisibleForTesting
    void readEntry(final ExecutableElement method, final AnnotationMirror mirror, final DirectiveSink sink) {
        final var written = writtenMembers(mirror);
        // An entry without a target describes the return value, which is the empty path.
        final var targetPath = pathOf(written, TARGET);
        final var targetSubject = Subjects.of(method, mirror, written.get(TARGET));

        if (declinesShape(method, mirror, written, sink)) {
            return;
        }

        rejectUnknownZone(method, mirror, written, sink);
        final var sourcePath = pathOf(written, SOURCE);
        if (written.containsKey(DEFAULT_VALUE)) {
            sink.bind(targetPath, List.of(), targetSubject);
            bindArgument(targetPath, sourcePath, targetSubject, sink);
        } else {
            sink.bind(targetPath, sourcePath, targetSubject);
        }
        declareMethod(method, mirror, targetPath, written, sink);
        OPTIONAL_MEMBERS.stream()
                .filter(written::containsKey)
                .map(key -> toInput(method, mirror, key, requireNonNull(written.get(key))))
                .forEach(input -> attach(targetPath, written.containsKey(DEFAULT_VALUE), input, sink));
    }

    @VisibleForTesting
    void declareMethod(
            final ExecutableElement method,
            final AnnotationMirror mirror,
            final List<String> targetPath,
            final java.util.Map<String, AnnotationValue> written,
            final DirectiveSink sink) {
        final var value = written.get(USING);
        if (value != null) {
            sink.using(targetPath, value.getValue().toString(), Subjects.of(method, mirror, value));
        }
    }

    // A zone that is none is wrong for each mapping, so it is an error at the declaration. What a format means depends
    // on the types of the mapping, so the strategy that reads it checks it.
    @VisibleForTesting
    void rejectUnknownZone(
            final ExecutableElement method,
            final AnnotationMirror mirror,
            final java.util.Map<String, AnnotationValue> written,
            final DirectiveSink sink) {
        final var value = written.get(ZONE);
        if (value != null && !values.isZone(value.getValue().toString())) {
            sink.reject(
                    Subjects.of(method, mirror, value),
                    "zone \"" + value.getValue() + "\" is not a zone that java.time.ZoneId knows");
        }
    }

    // A default applies in each case, so only its argument can read the source (design D4 of change
    // select-by-cost-only).
    @VisibleForTesting
    void bindArgument(
            final List<String> targetPath,
            final List<String> sourcePath,
            final Subject subject,
            final DirectiveSink sink) {
        sink.bind(argumentOf(targetPath), sourcePath, subject);
    }

    // A conversion can run before and after the default, so each other option is available on both sides.
    @VisibleForTesting
    void attach(
            final List<String> targetPath,
            final boolean hasArgument,
            final DirectiveInput input,
            final DirectiveSink sink) {
        sink.input(targetPath, input);
        if (hasArgument && !DEFAULT_VALUE.equals(input.getKey())) {
            sink.input(argumentOf(targetPath), input);
        }
    }

    @VisibleForTesting
    List<String> argumentOf(final List<String> targetPath) {
        return concat(targetPath.stream(), Stream.of(ARGUMENT)).collect(toUnmodifiableList());
    }

    // Enforces @Map's own shape rules, refusing the target path outright when violated.
    @VisibleForTesting
    boolean declinesShape(
            final ExecutableElement method,
            final AnnotationMirror mirror,
            final java.util.Map<String, AnnotationValue> written,
            final DirectiveSink sink) {
        final var shape = new Shape(method, mirror, written, sink);
        return shape.declinesUsing()
                || shape.declinesBothSourceAndConstant()
                || shape.declinesNeitherSourceNorConstant()
                || shape.declinesDefaultValueWithoutSource();
    }

    // One @Map entry's shape-rule context, so each rule is a single early-return branch.
    @RequiredArgsConstructor
    private static final class Shape {
        private final ExecutableElement method;
        private final AnnotationMirror mirror;
        private final java.util.Map<String, AnnotationValue> written;
        private final DirectiveSink sink;

        // A named method takes a value of the source.
        @VisibleForTesting
        boolean declinesUsing() {
            final var value = written.get(USING);
            if (value == null) {
                return false;
            }
            final var name = value.getValue().toString();
            final var reason = usingError(name);
            reason.ifPresent(text -> refuse(Subjects.of(method, mirror, value), text));
            return reason.isPresent();
        }

        @VisibleForTesting
        Optional<String> usingError(final String name) {
            if (name.isEmpty()) {
                return Optional.of("@Map 'using' is empty. Name a method, or remove it");
            }
            if (hasConstant()) {
                return Optional.of("@Map declares 'using' = \"" + name
                        + "\" and 'constant'. A constant is not converted" + " by a method; remove one of them");
            }
            return hasSource() ? Optional.empty() : optionWithoutSource();
        }

        // Without a source, the method gets the parameters by their names, so no option has a value to apply to.
        @VisibleForTesting
        Optional<String> optionWithoutSource() {
            return SOURCE_OPTIONS.stream()
                    .filter(written::containsKey)
                    .map(option -> "@Map '" + option + "' requires a 'source'")
                    .findFirst();
        }

        @VisibleForTesting
        boolean declinesBothSourceAndConstant() {
            if (!(hasSource() && hasConstant())) {
                return false;
            }
            refuse(
                    Subjects.of(method, mirror, written.get(CONSTANT)),
                    "@Map declares both 'source' and 'constant'; they are mutually exclusive");
            return true;
        }

        @VisibleForTesting
        boolean declinesNeitherSourceNorConstant() {
            if (hasSource() || hasConstant() || written.containsKey(USING)) {
                return false;
            }
            refuse(Subjects.of(method, mirror, written.get(TARGET)), "@Map must declare a 'source' or a 'constant'");
            return true;
        }

        @VisibleForTesting
        boolean declinesDefaultValueWithoutSource() {
            if (!written.containsKey(DEFAULT_VALUE) || hasSource()) {
                return false;
            }
            refuse(Subjects.of(method, mirror, written.get(DEFAULT_VALUE)), "@Map 'defaultValue' requires a 'source'");
            return true;
        }

        @VisibleForTesting
        boolean hasSource() {
            return written.containsKey(SOURCE);
        }

        @VisibleForTesting
        boolean hasConstant() {
            return written.containsKey(CONSTANT);
        }

        // Rejects the declaration outright, so the reason is reported whether or not the mapping is used.
        @VisibleForTesting
        void refuse(final Subject subject, final String message) {
            sink.reject(subject, message);
        }
    }

    // A default stands for an absent source, which the reverse direction does not have. A format and a zone say the
    // same in both directions. A constant has no source, so the line has no reverse and needs no statement.
    @VisibleForTesting
    Optional<Reversal> reversal(final DirectiveInput input) {
        if (DEFAULT_VALUE.equals(input.getKey())) {
            return Optional.of(dropped());
        }
        return CONSTANT.equals(input.getKey()) ? Optional.empty() : Optional.of(replacedBy(input));
    }

    @VisibleForTesting
    DirectiveInput toInput(
            final ExecutableElement method,
            final AnnotationMirror mirror,
            final String key,
            final AnnotationValue value) {
        final var input = scalar(key, value.getValue().toString(), Subjects.of(method, mirror, value));
        return reversal(input)
                .map(found -> input.withReversal(Optional.of(found)))
                .orElse(input);
    }
}
