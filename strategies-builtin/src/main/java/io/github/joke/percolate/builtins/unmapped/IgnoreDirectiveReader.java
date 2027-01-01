package io.github.joke.percolate.builtins.unmapped;

import com.google.auto.service.AutoService;
import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.Ignore;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.ExecutableElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.AnnotationEntries.entriesOf;
import static io.github.joke.percolate.builtins.AnnotationEntries.writtenMembers;

// Reads a method's @Ignore/@IgnoreList declarations into one DirectiveSink call for each path. One annotation names one
// side only, so that a reader of the code sees which side a line is about.
@CoverageIgnore
@AutoService(Extension.class)
@NoArgsConstructor
public final class IgnoreDirectiveReader implements DirectiveReader {

    private static final String TARGET = "target";
    private static final String SOURCE = "source";

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        entriesOf(Ignore.class, method).forEach(mirror -> readEntry(method, mirror, sink));
    }

    @VisibleForTesting
    void readEntry(final ExecutableElement method, final AnnotationMirror mirror, final DirectiveSink sink) {
        final var written = writtenMembers(mirror);
        final var reason = refusal(written);
        if (reason.isPresent()) {
            sink.reject(Subjects.of(method, mirror, null), reason.orElseThrow());
            return;
        }
        declare(method, mirror, written, TARGET, sink::ignoreTarget);
        declare(method, mirror, written, SOURCE, sink::ignoreSource);
    }

    // Why the annotation is wrong as it is written, or empty if it is not.
    @VisibleForTesting
    Optional<String> refusal(final Map<String, AnnotationValue> written) {
        return written.containsKey(TARGET) && written.containsKey(SOURCE)
                ? Optional.of("@Ignore names a source and a target. Use two annotations: @Ignore(source = ...) and"
                        + " @Ignore(target = ...)")
                : oneSideRefusal(written);
    }

    @VisibleForTesting
    Optional<String> oneSideRefusal(final Map<String, AnnotationValue> written) {
        return written.isEmpty()
                ? Optional.of("@Ignore names nothing. Add target = ... or source = ..., or remove it")
                : emptiness(written);
    }

    // An annotation with a member that names nothing, such as target = {}.
    @VisibleForTesting
    Optional<String> emptiness(final Map<String, AnnotationValue> written) {
        return written.values().stream().allMatch(value -> ((List<?>) value.getValue()).isEmpty())
                ? Optional.of("@Ignore has an empty list. Name a property, or remove it")
                : Optional.empty();
    }

    // One call for each path of the member, if the author wrote it.
    @VisibleForTesting
    void declare(
            final ExecutableElement method,
            final AnnotationMirror mirror,
            final Map<String, AnnotationValue> written,
            final String member,
            final BiConsumer<List<String>, Subject> call) {
        Optional.ofNullable(written.get(member)).ifPresent(value -> ((List<?>) value.getValue())
                .stream()
                        .map(AnnotationValue.class::cast)
                        .forEach(path -> call.accept(
                                List.of(path.getValue().toString().split("\\.", -1)),
                                Subjects.of(method, mirror, path))));
    }
}
