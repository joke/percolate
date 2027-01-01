package io.github.joke.percolate.builtins.equalname;

import com.google.auto.service.AutoService;
import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.MapAll;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.ExecutableElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.AnnotationEntries.entriesOf;
import static io.github.joke.percolate.builtins.AnnotationEntries.pathOf;
import static io.github.joke.percolate.builtins.AnnotationEntries.writtenMembers;

// Reads a method's @MapAll/@MapAllList declarations into one DirectiveSink call each. Which properties it supplies is
// not a question for a reader: it sees neither the classes nor the declarations of other readers.
@CoverageIgnore
@AutoService(Extension.class)
@NoArgsConstructor
public final class MapAllDirectiveReader implements DirectiveReader {

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        entriesOf(MapAll.class, method).forEach(mirror -> readEntry(method, mirror, sink));
    }

    // Each error of the declaration stands at the annotation.
    @VisibleForTesting
    void readEntry(final ExecutableElement method, final AnnotationMirror mirror, final DirectiveSink sink) {
        final var written = writtenMembers(mirror);
        final var subject = Subjects.of(method, mirror, null);
        final var over = written.get("over");
        // A written empty text names no object. For target and source it means the same as no text.
        if (over != null && over.getValue().toString().isEmpty()) {
            sink.reject(subject, "@MapAll has an empty over. Name the second object, or remove over");
            return;
        }
        sink.bindAll(pathOf(written, "target"), pathOf(written, "source"), pathOf(written, "over"), subject);
    }
}
