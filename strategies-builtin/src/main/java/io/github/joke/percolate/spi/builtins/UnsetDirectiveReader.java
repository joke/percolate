package io.github.joke.percolate.spi.builtins;

import com.google.auto.service.AutoService;
import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.Unset;
import io.github.joke.percolate.spi.DirectiveReader;
import io.github.joke.percolate.spi.DirectiveSink;
import io.github.joke.percolate.spi.Subjects;
import java.util.List;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.ExecutableElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.AnnotationEntries.entriesOf;
import static io.github.joke.percolate.spi.builtins.AnnotationEntries.writtenMembers;
import static java.util.Objects.requireNonNull;

// Reads a method's @Unset into one DirectiveSink call for each path.
@CoverageIgnore
@AutoService(DirectiveReader.class)
@NoArgsConstructor
public final class UnsetDirectiveReader implements DirectiveReader {

    @Override
    public void read(final ExecutableElement method, final DirectiveSink sink) {
        entriesOf(Unset.class, method).forEach(mirror -> readEntry(method, mirror, sink));
    }

    @VisibleForTesting
    void readEntry(final ExecutableElement method, final AnnotationMirror mirror, final DirectiveSink sink) {
        final var value = requireNonNull(writtenMembers(mirror).get("value"));
        ((List<?>) value.getValue())
                .stream()
                        .map(AnnotationValue.class::cast)
                        .forEach(path -> sink.unset(
                                List.of(path.getValue().toString().split("\\.", -1)),
                                Subjects.of(method, mirror, path)));
    }
}
