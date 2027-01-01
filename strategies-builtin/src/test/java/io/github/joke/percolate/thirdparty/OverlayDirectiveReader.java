package io.github.joke.percolate.thirdparty;

import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import java.util.List;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.VisibleForTesting;

// Declares a mapping of all equal names for the return value, with a second object if base names one.
public final class OverlayDirectiveReader implements DirectiveReader {

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        final var overlay = method.getAnnotation(Overlay.class);
        if (overlay == null) {
            return;
        }
        method.getAnnotationMirrors().stream()
                .filter(mirror -> ((TypeElement) mirror.getAnnotationType().asElement())
                        .getQualifiedName()
                        .contentEquals(Overlay.class.getCanonicalName()))
                .forEach(mirror -> sink.bindAll(
                        List.of(), path(overlay.patch()), path(overlay.base()), Subjects.of(method, mirror, null)));
    }

    @VisibleForTesting
    List<String> path(final String text) {
        return text.isEmpty() ? List.of() : List.of(text.split("\\."));
    }
}
