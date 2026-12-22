package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.generate.component.ComponentModel;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import java.util.List;
import java.util.Optional;
import javax.lang.model.util.Elements;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.processor.ProcessorOptions.COMPONENT_MODEL;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;

// Selects the component model and proves it usable. There is no fallback: a different model would give a class
// that compiles but that the container does not find (change add-component-models, design D4).
public final class ComponentModelResolver {

    private final List<ComponentModel> models;
    private final String token;
    private final Elements elements;

    // Written out because Lombok does not copy the @Named qualifier to a generated constructor parameter.
    @Inject
    ComponentModelResolver(
            final List<ComponentModel> models, @Named("componentModel") final String token, final Elements elements) {
        this.models = models;
        this.token = token;
        this.elements = elements;
    }

    // The selected model; empty after reporting why there is none.
    @VisibleForTesting
    Optional<ComponentModel> resolve(final MapperContext ctx) {
        final var selected =
                models.stream().filter(model -> model.token().equals(token)).findFirst();
        final var problems = selected.map(this::missingTypes).orElseGet(() -> List.of(unknownModel()));
        problems.forEach(problem -> ctx.report(error(none(), problem).asPermanent()));
        return problems.isEmpty() ? selected : Optional.empty();
    }

    @VisibleForTesting
    String unknownModel() {
        final var accepted = models.stream().map(ComponentModel::token).collect(joining(", "));
        return "unknown component model '" + token + "' in option " + COMPONENT_MODEL + ": accepted values are "
                + accepted;
    }

    @VisibleForTesting
    List<String> missingTypes(final ComponentModel model) {
        return concat(model.typeAnnotations().stream(), model.constructorAnnotations().stream())
                .map(ClassName::canonicalName)
                .filter(name -> elements.getTypeElement(name) == null)
                .map(name -> "component model '" + model.token() + "' needs " + name
                        + ", which is not on the compile classpath")
                .collect(toUnmodifiableList());
    }
}
