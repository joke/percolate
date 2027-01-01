package io.github.joke.percolate.builtins.methodcall;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.OnlyByName;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.directive.CallableSink;
import io.github.joke.percolate.spi.directive.DirectiveReader;
import io.github.joke.percolate.spi.directive.DirectiveSink;
import javax.lang.model.element.ExecutableElement;
import lombok.NoArgsConstructor;

// Declares each method with @OnlyByName as one that is called only by its name.
@AutoService(Extension.class)
@NoArgsConstructor
public final class OnlyByNameDirectiveReader implements DirectiveReader {

    @Override
    public void readMethod(final ExecutableElement method, final DirectiveSink sink) {
        // The annotation declares no mapping.
    }

    @Override
    public void readCallable(final ExecutableElement method, final CallableSink sink) {
        if (method.getAnnotation(OnlyByName.class) != null) {
            sink.onlyByName();
        }
    }
}
