package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.Nullability;
import java.util.Objects;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;

// Records the class of each question for the nullness of one mapper (design D6 of change
// align-nullness-with-jspecify): the annotations that answer it are in this class. The graph and the strategies do
// not know about it.
@RequiredArgsConstructor
final class RecordingNullabilityResolver implements NullabilityResolver {

    private final NullabilityResolver resolver;
    private final MapperContext context;

    @Override
    public Nullability resolve(final TypeMirror type, final Element scope) {
        Stream.iterate(scope, Objects::nonNull, Element::getEnclosingElement)
                .filter(TypeElement.class::isInstance)
                .map(TypeElement.class::cast)
                .findFirst()
                .ifPresent(declaring -> context.readClass(
                        declaring.getQualifiedName().toString()));
        return resolver.resolve(type, scope);
    }
}
