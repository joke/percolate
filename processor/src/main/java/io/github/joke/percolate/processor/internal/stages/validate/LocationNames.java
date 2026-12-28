package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.SourceTypes;
import io.github.joke.percolate.spi.Subject;
import jakarta.inject.Inject;
import java.util.Optional;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.spi.Subjects.none;
import static io.github.joke.percolate.spi.Subjects.resolve;
import static java.util.stream.Collectors.joining;

// Names the location of a subject in words, so that the text of an error is complete without its notes.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class LocationNames {

    private final SourceTypes sourceTypes;

    // The location of the subject, or empty if it names no element. The mapper is the fallback that Subjects asks for.
    @VisibleForTesting
    Optional<Location> locate(final Subject subject, final Element mapper) {
        if (none().equals(subject)) {
            return Optional.empty();
        }
        final var position = resolve(subject, mapper);
        final var element = position.getElement();
        final var annotation = Optional.ofNullable(position.getMirror())
                .map(mirror -> "@" + mirror.getAnnotationType().asElement().getSimpleName() + " on ")
                .orElse("");
        return Optional.of(new Location(subject, element, annotation + name(element), isInSource(element)));
    }

    // qualified.Class#member, or the qualified name of a class.
    @VisibleForTesting
    String name(final Element element) {
        if (element instanceof TypeElement) {
            return ((TypeElement) element).getQualifiedName().toString();
        }
        final var member = member(element);
        return owner(element.getEnclosingElement())
                .map(type -> type.getQualifiedName() + "#" + member)
                .orElse(member);
    }

    @VisibleForTesting
    String member(final Element element) {
        if (element instanceof ExecutableElement) {
            return element.getSimpleName()
                    + ((ExecutableElement) element)
                            .getParameters().stream()
                                    .map(parameter -> parameter.asType().toString())
                                    .collect(joining(",", "(", ")"));
        }
        return element.getSimpleName().toString();
    }

    // The class that the element is a part of.
    @VisibleForTesting
    Optional<TypeElement> owner(final @Nullable Element element) {
        var current = element;
        while (current != null && !(current instanceof TypeElement)) {
            current = current.getEnclosingElement();
        }
        return Optional.ofNullable((TypeElement) current);
    }

    // Whether the outermost class of the element is a source of the compilation. A note on anything else has no file.
    @VisibleForTesting
    boolean isInSource(final Element element) {
        var outermost = element instanceof TypeElement ? Optional.of((TypeElement) element) : owner(element);
        var enclosing = outermost.flatMap(type -> owner(type.getEnclosingElement()));
        while (enclosing.isPresent()) {
            outermost = enclosing;
            enclosing = owner(enclosing.orElseThrow().getEnclosingElement());
        }
        return outermost
                .filter(type -> sourceTypes.contains(type.getQualifiedName().toString()))
                .isPresent();
    }

    @Value
    static class Location {
        Subject subject;
        Element element;
        String name;
        boolean inSource;
    }
}
