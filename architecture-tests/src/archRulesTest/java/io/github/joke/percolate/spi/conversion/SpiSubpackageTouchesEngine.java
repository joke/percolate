package io.github.joke.percolate.spi.conversion;

import io.github.joke.percolate.processor.violators.EngineTouchesStrategy;

/** Violates: spi depends on neither the engine nor any strategy. In a subpackage of the spi package. */
public class SpiSubpackageTouchesEngine {
    public EngineTouchesStrategy reach() {
        return new EngineTouchesStrategy();
    }
}
