package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.ScopeInputOverride;
import io.github.joke.percolate.spi.directive.Visibility;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Set;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.IntStream.range;

// The parameters of a method as its declarations name them: which one is its source, and which are ambient.
@NoArgsConstructor(onConstructor_ = @Inject)
class MethodSources {

    // The types of the parameters that are not ambient.
    @VisibleForTesting
    List<TypeMirror> types(final MethodDirectives directives) {
        final var method = directives.getMethod();
        return indexes(directives).stream().map(method.getParameterTypes()::get).collect(toUnmodifiableList());
    }

    // The names of the parameters that are not ambient.
    @VisibleForTesting
    List<String> names(final MethodDirectives directives) {
        final var parameters = directives.getMethod().getMethod().getParameters();
        return indexes(directives).stream()
                .map(index -> name(directives, parameters.get(index)))
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    List<Integer> indexes(final MethodDirectives directives) {
        final var parameters = directives.getMethod().getMethod().getParameters();
        final var ambient = ambient(directives);
        return range(0, parameters.size())
                .filter(index -> !ambient.contains(name(directives, parameters.get(index))))
                .boxed()
                .collect(toUnmodifiableList());
    }

    // The names of the ambient parameters.
    @VisibleForTesting
    Set<String> ambient(final MethodDirectives directives) {
        return directives.getScopeInputOverrides().stream()
                .filter(override -> override.getVisibility() == Visibility.INHERITED)
                .map(ScopeInputOverride::getName)
                .collect(toUnmodifiableSet());
    }

    // The published name of the parameter, else its own one.
    @VisibleForTesting
    String name(final MethodDirectives directives, final VariableElement parameter) {
        return directives.getScopeInputOverrides().stream()
                .filter(override -> override.getParameter().equals(parameter))
                .map(ScopeInputOverride::getName)
                .findFirst()
                .orElseGet(() -> parameter.getSimpleName().toString());
    }
}
