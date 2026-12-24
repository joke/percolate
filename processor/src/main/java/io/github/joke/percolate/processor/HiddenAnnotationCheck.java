package io.github.joke.percolate.processor;

import io.github.joke.percolate.processor.nullability.ClassFileNullness;
import io.github.joke.percolate.processor.nullability.HiddenTypeAnnotations;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.ProcessorOptions.NULLNESS_UNREADABLE;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.iterate;

// The error for compiled classes whose @Nullable annotations the compiler hides (designs D5 and D7 of change
// align-nullness-with-jspecify). Such a class would otherwise be read as if it had none, and the generated code would
// pass null on without a sign.
class HiddenAnnotationCheck {

    private static final int FIRST_VERSION_WITH_THE_ARGUMENT = 17;

    private final ProcessorOptions options;
    private final HiddenTypeAnnotations hiddenTypeAnnotations;
    private final ClassFileNullness classFileNullness;
    private final Elements elements;

    private final int compilerVersion;

    // Written out because Lombok does not copy the @Named qualifier to a generated constructor parameter.
    @Inject
    HiddenAnnotationCheck(
            final ProcessorOptions options,
            final HiddenTypeAnnotations hiddenTypeAnnotations,
            final ClassFileNullness classFileNullness,
            final Elements elements,
            @Named("compilerVersion") final int compilerVersion) {
        this.options = options;
        this.hiddenTypeAnnotations = hiddenTypeAnnotations;
        this.classFileNullness = classFileNullness;
        this.elements = elements;
        this.compilerVersion = compilerVersion;
    }

    // One error for each of the classes that is compiled, hides annotations and has one for nullable.
    @VisibleForTesting
    List<Diagnostic> errors(final Set<String> classes, final Set<String> sourceTypes) {
        if (options.getNullness().isIgnoreUnreadable() || !hiddenTypeAnnotations.isHidden()) {
            return List.of();
        }
        return classes.stream()
                .map(elements::getTypeElement)
                .filter(Objects::nonNull)
                .filter(type -> !sourceTypes.contains(outermostClass(type)))
                .filter(classFileNullness::namesNullableAnnotation)
                .map(type -> Diagnostic.error(
                        Subjects.none(), message(type.getQualifiedName().toString())))
                .collect(toUnmodifiableList());
    }

    // A nested class comes from source if its outermost class does.
    @VisibleForTesting
    String outermostClass(final TypeElement type) {
        return iterate((Element) type, TypeElement.class::isInstance, Element::getEnclosingElement)
                .map(TypeElement.class::cast)
                .reduce(type, (inner, outer) -> outer)
                .getQualifiedName()
                .toString();
    }

    @VisibleForTesting
    String message(final String className) {
        final var solution = compilerVersion < FIRST_VERSION_WITH_THE_ARGUMENT
                ? "Use a recent version of JDK 17 or later. "
                : "Add the compiler argument -XDaddTypeAnnotationsToSymbol=true. If it is already set, update the JDK. ";
        return "cannot read the @Nullable annotations of the compiled class " + className
                + ", because this compiler hides them. " + solution + "To accept the risk, set -A"
                + NULLNESS_UNREADABLE + "=ignore";
    }
}
