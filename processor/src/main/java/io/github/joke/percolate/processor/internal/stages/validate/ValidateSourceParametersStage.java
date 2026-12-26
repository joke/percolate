package io.github.joke.percolate.processor.internal.stages.validate;

import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.stages.Stage;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.ScopeInputOverride;
import io.github.joke.percolate.processor.model.Signatures;
import io.github.joke.percolate.spi.Subjects;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.VariableElement;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toUnmodifiableList;

// Two parameters of one method may not publish the same name, because a name is how a source path and an ambient value
// select one. A name is the parameter's own simple name unless a reader published a different one, such as the key of
// @Ambient.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class ValidateSourceParametersStage implements Stage {

    @Override
    public void run(final MapperContext ctx) {
        final var methodDirectives = ctx.getMethodDirectives();
        if (methodDirectives == null) {
            return;
        }
        methodDirectives.forEach(directives -> validate(directives, ctx));
    }

    // Each parameter after the first one with a name is an error, at its own place.
    @VisibleForTesting
    void validate(final MethodDirectives directives, final MapperContext ctx) {
        final var overrideByParam = overridesByParameter(directives);
        directives.getMethod().getMethod().getParameters().stream()
                .collect(groupingBy(param -> nameOf(param, overrideByParam), LinkedHashMap::new, toUnmodifiableList()))
                .forEach((name, sharing) -> report(name, sharing, directives, ctx));
    }

    // The reader-published override per parameter, if any; a parameter named twice keeps the first override.
    @VisibleForTesting
    Map<VariableElement, ScopeInputOverride> overridesByParameter(final MethodDirectives directives) {
        return directives.getScopeInputOverrides().stream()
                .collect(toMap(ScopeInputOverride::getParameter, override -> override, (first, second) -> first));
    }

    @VisibleForTesting
    void report(
            final String name,
            final List<? extends VariableElement> sharing,
            final MethodDirectives directives,
            final MapperContext ctx) {
        final var method = directives.getMethod();
        sharing.stream()
                .skip(1)
                .forEach(param -> ctx.report(
                        method.getMethod(),
                        error(
                                        Subjects.of(param, null, null),
                                        Signatures.of(method) + ": two parameters have the name '" + name
                                                + "'. Give one of them a different name")
                                .asPermanent()));
    }

    @VisibleForTesting
    String nameOf(final VariableElement param, final Map<VariableElement, ScopeInputOverride> overrideByParam) {
        final var override = overrideByParam.get(param);
        return override == null ? param.getSimpleName().toString() : override.getName();
    }
}
