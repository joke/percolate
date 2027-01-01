package io.github.joke.percolate.thirdparty;

import io.github.joke.percolate.spi.directive.CallableSink;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import javax.lang.model.element.ExecutableElement;

// Declares each method with @Unlisted as one that is called only by its name.
public final class UnlistedDirectiveReader implements DirectiveReader {

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        // The annotation declares no mapping.
    }

    @Override
    public void readCallable(final ExecutableElement method, final CallableSink sink) {
        if (method.getAnnotation(Unlisted.class) != null) {
            sink.onlyByName();
        }
    }
}
