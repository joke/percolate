package io.github.joke.percolate.spi;

import javax.lang.model.SourceVersion;

/** What a {@link BodyCodegen} renders against: the {@link IncomingValues} and the target {@link SourceVersion}. */
public interface BodyRenderContext extends IncomingValues {

    /** The target {@link SourceVersion} the generated code must compile against. */
    SourceVersion sourceVersion();
}
