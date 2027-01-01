package io.github.joke.percolate.thirdparty;

import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.ExecutableElement;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.directive.DirectiveInput.scalar;
import static io.github.joke.percolate.spi.directive.Reversal.refused;
import static io.github.joke.percolate.spi.directive.Reversal.replacedBy;

// Translates @Link into a binding with its option, and @Mirror into a reverse declaration.
public final class LinkDirectiveReader implements DirectiveReader {

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        if (method.getAnnotation(Mirror.class) != null) {
            sink.reverse(Optional.empty(), Subjects.of(method, null, null));
        }
        link(method, sink);
    }

    @VisibleForTesting
    void link(final ExecutableElement method, final DirectiveSink sink) {
        final var link = method.getAnnotation(Link.class);
        if (link == null) {
            return;
        }
        final var subject = Subjects.of(method, null, null);
        final var target = List.of(link.target().split("\\."));
        sink.bind(target, List.of(link.source().split("\\.")), subject);
        if (!link.format().isEmpty()) {
            sink.input(target, format(link, subject));
        }
    }

    @VisibleForTesting
    DirectiveInput format(final Link link, final Subject subject) {
        final var input = scalar("format", link.format(), subject);
        if (!link.refusal().isEmpty()) {
            return input.withReversal(Optional.of(refused("", link.refusal())));
        }
        return link.reverseFormat().isEmpty()
                ? input
                : input.withReversal(Optional.of(replacedBy(scalar("format", link.reverseFormat(), subject))));
    }
}
