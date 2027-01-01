package io.github.joke.percolate.thirdparty;

import io.github.joke.percolate.spi.directive.CallableSink;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.VariableElement;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.directive.Visibility.INHERITED;

// Translates @FromContext into an inherited scope input of each method that percolate generates or can call.
public final class ContextDirectiveReader implements DirectiveReader {

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        // The annotation declares no mapping.
    }

    @Override
    public void readCallable(final ExecutableElement method, final CallableSink sink) {
        method.getParameters().forEach(parameter -> publish(parameter, sink));
    }

    @VisibleForTesting
    void publish(final VariableElement parameter, final CallableSink sink) {
        final var annotation = parameter.getAnnotation(FromContext.class);
        if (annotation != null) {
            sink.scopeInput(parameter, annotation.value(), INHERITED);
        }
    }
}
