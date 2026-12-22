package io.github.joke.percolate.processor.declaration;

import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.Mapper;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.List;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;

// The thin javax.lang.model leaf of used-type discovery. A class value of an annotation cannot be loaded during
// compilation, so it is read from the annotation mirror. javac itself rejects a type the mapper cannot access. A type
// without @Mapper(uses) gives an empty list.
@CoverageIgnore
@NoArgsConstructor(onConstructor_ = @Inject)
public final class UsedTypeReader {

    @VisibleForTesting
    public List<UsedTypeDescriptor> declared(final TypeElement mapperType) {
        return mapperType.getAnnotationMirrors().stream()
                .filter(this::isMapper)
                .flatMap(mirror -> mirror.getElementValues().entrySet().stream()
                        .filter(entry -> entry.getKey().getSimpleName().contentEquals("uses"))
                        .flatMap(entry -> ((List<?>) entry.getValue().getValue())
                                .stream().map(value -> describe(mapperType, mirror, (AnnotationValue) value))))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isMapper(final AnnotationMirror mirror) {
        return ((TypeElement) mirror.getAnnotationType().asElement())
                .getQualifiedName()
                .contentEquals(Mapper.class.getCanonicalName());
    }

    @VisibleForTesting
    UsedTypeDescriptor describe(
            final TypeElement mapperType, final AnnotationMirror mirror, final AnnotationValue value) {
        final var position = Subjects.of(mapperType, mirror, value);
        final var type = (TypeMirror) value.getValue();
        if (!(type instanceof DeclaredType)) {
            return new UsedTypeDescriptor(null, type.toString(), type.toString(), false, false, position);
        }
        final var element = (TypeElement) ((DeclaredType) type).asElement();
        return new UsedTypeDescriptor(
                element,
                element.getQualifiedName().toString(),
                element.getSimpleName().toString(),
                !element.getTypeParameters().isEmpty(),
                element.getAnnotationMirrors().stream().anyMatch(this::isMapper),
                position);
    }
}
