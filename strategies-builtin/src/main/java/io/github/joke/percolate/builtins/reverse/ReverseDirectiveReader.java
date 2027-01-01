package io.github.joke.percolate.builtins.reverse;

import com.google.auto.service.AutoService;
import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.Reverse;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import java.util.Optional;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.ExecutableElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.AnnotationEntries.entriesOf;
import static io.github.joke.percolate.builtins.AnnotationEntries.writtenMembers;
import static java.util.function.Predicate.not;

// Reads a method's @Reverse declaration into one DirectiveSink call. Which method is the first one is not a question
// for
// a reader: it sees one method only.
@CoverageIgnore
@AutoService(Extension.class)
@NoArgsConstructor
public final class ReverseDirectiveReader implements DirectiveReader {

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        entriesOf(Reverse.class, method).forEach(mirror -> readEntry(method, mirror, sink));
    }

    // A written empty name means the same as no name.
    @VisibleForTesting
    void readEntry(final ExecutableElement method, final AnnotationMirror mirror, final DirectiveSink sink) {
        final var name = Optional.ofNullable(writtenMembers(mirror).get("value"))
                .map(value -> value.getValue().toString())
                .filter(not(String::isEmpty));
        sink.reverse(name, Subjects.of(method, mirror, null));
    }
}
