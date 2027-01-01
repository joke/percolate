package io.github.joke.percolate.spi.type;

public enum Nullability {
    NULLABLE,
    NON_NULL;

    /**
     * Whether a value with this nullness can be used where {@code demanded} is needed. Only {@code NULLABLE} for
     * {@code NON_NULL} does not fit, so the relation is transitive.
     */
    public boolean fits(final Nullability demanded) {
        return this != NULLABLE || demanded != NON_NULL;
    }
}
