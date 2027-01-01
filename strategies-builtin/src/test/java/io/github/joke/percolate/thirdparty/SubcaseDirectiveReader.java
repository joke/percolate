package io.github.joke.percolate.thirdparty;

import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.directive.DirectiveInput.structured;
import static io.github.joke.percolate.spi.directive.Reversal.dropped;
import static io.github.joke.percolate.spi.directive.Reversal.refused;
import static io.github.joke.percolate.spi.directive.Reversal.replacedBy;
import static io.github.joke.percolate.thirdparty.Subcase.Statement.DROPPED;
import static io.github.joke.percolate.thirdparty.Subcase.Statement.REFUSED;
import static io.github.joke.percolate.thirdparty.Subcase.Statement.REPLACED;
import static java.util.stream.Collectors.toUnmodifiableList;

// Translates @Subcase into branches that the strategy of @MapSubtype reads.
public final class SubcaseDirectiveReader implements DirectiveReader {

    private static final String KEY = "@MapSubtype";

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        final var subcase = method.getAnnotation(Subcase.class);
        if (subcase == null) {
            return;
        }
        method.getAnnotationMirrors().stream()
                .filter(mirror -> ((TypeElement) mirror.getAnnotationType().asElement())
                        .getQualifiedName()
                        .contentEquals(Subcase.class.getCanonicalName()))
                .forEach(mirror -> publish(subcase, mirror, Subjects.of(method, mirror, null), sink));
    }

    @VisibleForTesting
    void publish(
            final Subcase subcase, final AnnotationMirror mirror, final Subject subject, final DirectiveSink sink) {
        final var sources = classNames(mirror, "sources");
        final var targets = classNames(mirror, "targets");
        for (var index = 0; index < sources.size(); index++) {
            sink.branch(stated(subcase, sources.get(index), targets.get(index), subject));
        }
    }

    @VisibleForTesting
    DirectiveInput stated(final Subcase subcase, final String source, final String target, final Subject subject) {
        final var branch = branch(source, target, subject);
        final var reverse = subcase.reverse();
        if (reverse == REPLACED) {
            return branch.withReversal(Optional.of(replacedBy(branch(target, source, subject))));
        }
        if (reverse == DROPPED) {
            return branch.withReversal(Optional.of(dropped()));
        }
        return reverse == REFUSED ? branch.withReversal(Optional.of(refused("", subcase.reason()))) : branch;
    }

    @VisibleForTesting
    DirectiveInput branch(final String source, final String target, final Subject subject) {
        return structured(KEY, Map.of("source", source, "target", target), subject);
    }

    @VisibleForTesting
    List<String> classNames(final AnnotationMirror mirror, final String member) {
        return mirror.getElementValues().entrySet().stream()
                .filter(entry -> entry.getKey().getSimpleName().contentEquals(member))
                .flatMap(entry -> ((List<?>) entry.getValue().getValue()).stream())
                .map(value -> ((AnnotationValue) value).getValue().toString())
                .collect(toUnmodifiableList());
    }
}
