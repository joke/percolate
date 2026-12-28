package io.github.joke.percolate.thirdparty;

import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.DirectiveReader;
import io.github.joke.percolate.spi.DirectiveSink;
import io.github.joke.percolate.spi.Reversal;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.ExecutableElement;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.DirectiveInput.scalar;

// Translates @Link into a binding with its option, and @Mirror into a reverse declaration.
public final class LinkDirectiveReader implements DirectiveReader {

    @Override
    public void read(final ExecutableElement method, final DirectiveSink sink) {
        if (method.getAnnotation(Mirror.class) != null) {
            sink.reverse(Optional.empty(), Subjects.of(method, null, null));
        }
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
            return input.withReversal(Optional.of(Reversal.refused("", link.refusal())));
        }
        return link.reverseFormat().isEmpty()
                ? input
                : input.withReversal(Optional.of(Reversal.replacedBy(scalar("format", link.reverseFormat(), subject))));
    }
}
