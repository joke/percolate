package io.github.joke.percolate.processor.internal.stages;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.spi.type.Modifiability;
import io.github.joke.percolate.spi.type.Nullability;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Objects;
import java.util.Optional;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.RequiredArgsConstructor;

import static java.util.stream.Stream.iterate;

// Records the class of each question for the nullness of one mapper (design D6 of change
// align-nullness-with-jspecify): the annotations that answer it are in this class. The graph and the strategies do
// not know about it.
@RequiredArgsConstructor
public final class RecordingNullabilityResolver implements NullabilityResolver {

    private final NullabilityResolver resolver;
    private final MapperContext context;

    @Override
    public TypeUse resolve(final TypeMirror type, final Element scope) {
        iterate(scope, Objects::nonNull, Element::getEnclosingElement)
                .filter(TypeElement.class::isInstance)
                .map(TypeElement.class::cast)
                .findFirst()
                .ifPresent(declaring ->
                        context.readClass(declaring.getQualifiedName().toString()));
        return resolver.resolve(type, scope);
    }

    @Override
    public Optional<Nullability> annotatedNullness(final TypeMirror type) {
        return resolver.annotatedNullness(type);
    }

    @Override
    public Optional<Modifiability> annotatedModifiability(final TypeMirror type) {
        return resolver.annotatedModifiability(type);
    }
}
