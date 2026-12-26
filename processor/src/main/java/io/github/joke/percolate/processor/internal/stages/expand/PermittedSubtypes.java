package io.github.joke.percolate.processor.internal.stages.expand;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.SneakyThrows;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// The subtypes that a sealed type permits. The processor is compiled for Java 11 and TypeElement has the question only
// since Java 17, so it is asked by reflection: on the exported interface, not on the class of the compiler.
class PermittedSubtypes {

    @VisibleForTesting
    @SneakyThrows
    List<TypeMirror> of(final TypeElement element) {
        final var question = question();
        if (question.isEmpty()) {
            return List.of();
        }
        final var permitted = (List<?>) question.orElseThrow().invoke(element);
        return permitted.stream().map(TypeMirror.class::cast).collect(toUnmodifiableList());
    }

    // Empty for a compiler that does not know sealed types.
    @VisibleForTesting
    Optional<Method> question() {
        try {
            return Optional.of(TypeElement.class.getMethod("getPermittedSubclasses"));
        } catch (final NoSuchMethodException e) {
            return Optional.empty();
        }
    }
}
