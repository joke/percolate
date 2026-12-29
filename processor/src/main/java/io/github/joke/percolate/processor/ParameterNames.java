package io.github.joke.percolate.processor;

import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.Objects.requireNonNull;
import static java.util.function.Predicate.not;
import static java.util.stream.Collectors.joining;
import static java.util.stream.IntStream.range;
import static javax.lang.model.element.ElementKind.CONSTRUCTOR;

// Whether the names of the parameters of a method or a constructor are known. A class file does not always contain
// them,
// and javac then gives arg0, arg1 and so on. This is the one place of the rule.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ParameterNames {

    private static final String PREFIX = "arg";

    private final SourceTypes sourceTypes;

    // What an error says about the executable, or empty if its names are known.
    public Optional<String> unknown(final ExecutableElement executable) {
        return Optional.of(executable).filter(not(this::areKnown)).map(this::text);
    }

    @VisibleForTesting
    boolean areKnown(final ExecutableElement executable) {
        return sourceTypes.declares(executable) || !isNumbered(executable.getParameters());
    }

    // Whether the names are exactly arg0 to argN, in this order.
    @VisibleForTesting
    boolean isNumbered(final List<? extends VariableElement> parameters) {
        return !parameters.isEmpty()
                && range(0, parameters.size())
                        .allMatch(index ->
                                parameters.get(index).getSimpleName().toString().equals(PREFIX + index));
    }

    @VisibleForTesting
    String text(final ExecutableElement executable) {
        final var owner = (TypeElement) requireNonNull(executable.getEnclosingElement());
        final var type = owner.getQualifiedName().toString();
        final var member = executable.getKind() == CONSTRUCTOR
                ? "constructor " + owner.getSimpleName()
                : "method " + executable.getSimpleName();
        final var types = executable.getParameters().stream()
                .map(parameter -> parameter.asType().toString())
                .collect(joining(",", "(", ")"));
        return "the class file of " + type + " does not contain the parameter names of the " + member + types
                + ". Compile " + type + " with -parameters";
    }
}
