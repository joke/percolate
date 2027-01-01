package io.github.joke.percolate.builtins.subtype;

import com.google.auto.service.AutoService;
import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.MapSubtype;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import java.util.Map;
import java.util.Optional;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.ExecutableElement;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.AnnotationEntries.entriesOf;
import static io.github.joke.percolate.builtins.AnnotationEntries.writtenMembers;
import static io.github.joke.percolate.spi.directive.DirectiveInput.structured;
import static io.github.joke.percolate.spi.directive.Reversal.refused;
import static java.util.Objects.requireNonNull;

// Reads a method's @MapSubtype/@MapSubtypeList declarations into one branch each. A branch gives the two classes as
// their names; the strategy asks for the types. Both members are mandatory, so there is no presence decision. A branch
// has no reverse.
@CoverageIgnore
@AutoService(Extension.class)
@NoArgsConstructor
public final class MapSubtypeDirectiveReader implements DirectiveReader {

    static final String SUBTYPE_KEY = "@MapSubtype";
    static final String SOURCE = "source";
    static final String TARGET = "target";

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        entriesOf(MapSubtype.class, method).forEach(mirror -> sink.branch(toBranch(method, mirror)));
    }

    // The error of a branch stands at its source class.
    @VisibleForTesting
    DirectiveInput toBranch(final ExecutableElement method, final AnnotationMirror mirror) {
        final var written = writtenMembers(mirror);
        final var sourceValue = requireNonNull(written.get(SOURCE));
        final var targetValue = requireNonNull(written.get(TARGET));
        return structured(
                        SUBTYPE_KEY,
                        Map.of(
                                SOURCE,
                                sourceValue.getValue().toString(),
                                TARGET,
                                targetValue.getValue().toString()),
                        Subjects.of(method, mirror, sourceValue))
                .withReversal(Optional.of(refused("", "@MapSubtype cannot be reversed")));
    }
}
