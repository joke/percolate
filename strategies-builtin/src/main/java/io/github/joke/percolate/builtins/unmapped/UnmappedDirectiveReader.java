package io.github.joke.percolate.builtins.unmapped;

import com.google.auto.service.AutoService;
import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.Unmapped;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import io.github.joke.percolate.spi.directive.LevelSink;
import io.github.joke.percolate.spi.directive.UnmappedLevel;
import io.github.joke.percolate.spi.directive.UnmappedSide;
import java.util.Map;
import java.util.Optional;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.AnnotationEntries.entriesOf;
import static io.github.joke.percolate.builtins.AnnotationEntries.writtenMembers;
import static java.util.function.Predicate.not;

// Reads @Unmapped of a method or of a mapper type into one level for each side that it states.
@CoverageIgnore
@AutoService(Extension.class)
@NoArgsConstructor
public final class UnmappedDirectiveReader implements DirectiveReader {

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        readLevels(method, sink);
    }

    @Override
    public void readMapper(final TypeElement mapper, final LevelSink sink) {
        readLevels(mapper, sink);
    }

    @VisibleForTesting
    void readLevels(final Element element, final LevelSink sink) {
        entriesOf(Unmapped.class, element).forEach(mirror -> readEntry(element, mirror, sink));
    }

    @VisibleForTesting
    void readEntry(final Element element, final AnnotationMirror mirror, final LevelSink sink) {
        final var written = writtenMembers(mirror);
        final var target = level(written, "target");
        final var source = level(written, "source");
        if (target.isEmpty() && source.isEmpty()) {
            sink.reject(
                    Subjects.of(element, mirror, null),
                    "@Unmapped states no level. Add target = ... or source = ..., or remove it");
            return;
        }
        target.ifPresent(level -> sink.unmapped(UnmappedSide.TARGET, level));
        source.ifPresent(level -> sink.unmapped(UnmappedSide.SOURCE, level));
    }

    // The level that the member states, or empty if it is not written or is INHERIT.
    @VisibleForTesting
    Optional<UnmappedLevel> level(final Map<String, AnnotationValue> written, final String member) {
        return Optional.ofNullable(written.get(member))
                .map(value -> value.getValue().toString())
                .filter(not("INHERIT"::equals))
                .map(UnmappedLevel::valueOf);
    }
}
