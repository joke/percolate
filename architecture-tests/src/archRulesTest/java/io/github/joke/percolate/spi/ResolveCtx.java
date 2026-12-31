package io.github.joke.percolate.spi;

import javax.lang.model.util.Types;

/** Violates: the SPI has no exception for the compiler services, also not this interface. */
public interface ResolveCtx {
    Types types();
}
