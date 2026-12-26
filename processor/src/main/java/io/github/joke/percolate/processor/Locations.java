package io.github.joke.percolate.processor;

import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.util.Elements;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.processor.Location.NONE;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static javax.lang.model.util.ElementFilter.methodsIn;

// Turns the position of a diagnostic into a Location, and finds it again in a later round.
@RequiredArgsConstructor(onConstructor_ = @Inject)
class Locations {

    private final Elements elements;

    // The location of the position. The mapper type stands for a diagnostic without a position of its own.
    @VisibleForTesting
    Location of(final Subject subject, final TypeElement mapperType) {
        final var position = Subjects.resolve(subject, mapperType);
        final var element = position.getElement();
        final var owner = element instanceof VariableElement ? requireNonNull(element.getEnclosingElement()) : element;
        final var parameter = element instanceof VariableElement
                ? ((ExecutableElement) owner).getParameters().indexOf(element)
                : NONE;
        final var method = owner instanceof ExecutableElement ? signature((ExecutableElement) owner) : "";
        final var type = (TypeElement) (method.isEmpty() ? owner : requireNonNull(owner.getEnclosingElement()));
        final var mirror = position.getMirror();
        final var annotation = mirror == null ? NONE : mirrors(element).indexOf(mirror);
        return member(
                new Location(type.getQualifiedName().toString(), method, parameter, annotation, "", NONE),
                mirror,
                position.getValue());
    }

    // The location with the member that has the value, directly or as an item of its array.
    @VisibleForTesting
    Location member(
            final Location location, final @Nullable AnnotationMirror mirror, final @Nullable AnnotationValue value) {
        if (mirror == null || value == null) {
            return location;
        }
        return mirror.getElementValues().entrySet().stream()
                .flatMap(entry -> item(entry.getValue(), value)
                        .map(index -> new Location(
                                location.getType(),
                                location.getMethod(),
                                location.getParameter(),
                                location.getAnnotation(),
                                entry.getKey().getSimpleName().toString(),
                                index))
                        .stream())
                .findFirst()
                .orElse(location);
    }

    // NONE if held is the value itself, its index if held is an array with it, else empty.
    @VisibleForTesting
    Optional<Integer> item(final AnnotationValue held, final AnnotationValue value) {
        if (held == value) {
            return Optional.of(NONE);
        }
        final var content = held.getValue();
        if (!(content instanceof List)) {
            return Optional.empty();
        }
        final var index = ((List<?>) content).indexOf(value);
        return index < 0 ? Optional.empty() : Optional.of(index);
    }

    // The subject at the location in this round, or empty if the type does not exist. A method or an annotation that is
    // not found again leaves the type.
    Optional<Subject> find(final Location location) {
        return Optional.ofNullable(elements.getTypeElement(location.getType())).map(type -> subject(type, location));
    }

    @VisibleForTesting
    Subject subject(final TypeElement type, final Location location) {
        final var element = element(type, location);
        final var mirrors = mirrors(element);
        final var index = location.getAnnotation();
        final var mirror = index < 0 || index >= mirrors.size() ? null : mirrors.get(index);
        return Subjects.of(element, mirror, mirror == null ? null : value(mirror, location));
    }

    @VisibleForTesting
    Element element(final TypeElement type, final Location location) {
        if (location.getMethod().isEmpty()) {
            return type;
        }
        final Optional<ExecutableElement> method = methodsIn(type.getEnclosedElements()).stream()
                .filter(candidate -> signature(candidate).equals(location.getMethod()))
                .findFirst();
        final var parameter = location.getParameter();
        return method.<Element>map(found ->
                        parameter < 0 || parameter >= found.getParameters().size()
                                ? found
                                : found.getParameters().get(parameter))
                .orElse(type);
    }

    @VisibleForTesting
    @Nullable
    AnnotationValue value(final AnnotationMirror mirror, final Location location) {
        final var held = mirror.getElementValues().entrySet().stream()
                .filter(entry -> entry.getKey().getSimpleName().toString().equals(location.getMember()))
                .map(Map.Entry::getValue)
                .findFirst();
        if (location.getItem() < 0) {
            return held.orElse(null);
        }
        return held.map(AnnotationValue::getValue)
                .filter(List.class::isInstance)
                .map(content -> (List<?>) content)
                .filter(content -> location.getItem() < content.size())
                .map(content -> (AnnotationValue) content.get(location.getItem()))
                .orElse(null);
    }

    @VisibleForTesting
    String signature(final ExecutableElement method) {
        return method.getSimpleName()
                + range(0, method.getParameters().size())
                        .mapToObj(index ->
                                method.getParameters().get(index).asType().toString())
                        .collect(joining(",", "(", ")"));
    }

    // Each annotation of element, also the ones inside of a container annotation, in the order of the source.
    @VisibleForTesting
    List<AnnotationMirror> mirrors(final Element element) {
        return element.getAnnotationMirrors().stream().flatMap(this::nested).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    Stream<AnnotationMirror> nested(final AnnotationMirror mirror) {
        return Stream.concat(
                Stream.of(mirror),
                mirror.getElementValues().values().stream().flatMap(value -> inside(value.getValue())));
    }

    @VisibleForTesting
    Stream<AnnotationMirror> inside(final Object content) {
        if (content instanceof AnnotationMirror) {
            return nested((AnnotationMirror) content);
        }
        return content instanceof List
                ? ((List<?>) content).stream().flatMap(item -> inside(((AnnotationValue) item).getValue()))
                : Stream.empty();
    }
}
