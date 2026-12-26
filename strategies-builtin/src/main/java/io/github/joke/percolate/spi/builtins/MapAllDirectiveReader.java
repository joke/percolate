package io.github.joke.percolate.spi.builtins;

import com.google.auto.service.AutoService;
import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.spi.DirectiveReader;
import io.github.joke.percolate.spi.DirectiveSink;
import io.github.joke.percolate.spi.Subjects;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.ExecutableElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.AnnotationEntries.entriesOf;
import static io.github.joke.percolate.spi.builtins.AnnotationEntries.writtenMembers;

// Reads a method's @MapAll/@MapAllList declarations into one DirectiveSink call each. Which properties it supplies is
// not a question for a reader: it sees neither the classes nor the declarations of other readers.
@CoverageIgnore
@AutoService(DirectiveReader.class)
@NoArgsConstructor
public final class MapAllDirectiveReader implements DirectiveReader {

    @Override
    public void read(final ExecutableElement method, final DirectiveSink sink) {
        entriesOf(MapAll.class, method).forEach(mirror -> readEntry(method, mirror, sink));
    }

    // Each error of the declaration stands at the annotation.
    @VisibleForTesting
    void readEntry(final ExecutableElement method, final AnnotationMirror mirror, final DirectiveSink sink) {
        final var written = writtenMembers(mirror);
        sink.bindAll(pathOf(written, "target"), pathOf(written, "source"), Subjects.of(method, mirror, null));
    }

    // The path that member declares, or the empty path if it is not written or empty.
    @VisibleForTesting
    List<String> pathOf(final Map<String, AnnotationValue> written, final String member) {
        final var value = written.get(member);
        final var path = value == null ? "" : value.getValue().toString();
        return path.isEmpty() ? List.of() : List.of(path.split("\\.", -1));
    }
}
