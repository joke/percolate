package io.github.joke.percolate.spi;

import javax.lang.model.type.TypeMirror;
import lombok.Value;

import static io.github.joke.percolate.spi.Nullability.NULLABLE;

/**
 * The type and the nullness of the one source that a {@link ProduceDemand} can use. A strategy reads it to decide what
 * it offers. The engine connects the port, so this is not a candidate and gives no access to the graph.
 */
@Value
public class DeclaredSource {
    TypeMirror type;
    Nullability nullness;

    /** Whether the source can be {@code null}, or is an {@code Optional} that can be empty. */
    public boolean canBeAbsent(final ResolveCtx ctx) {
        return nullness == NULLABLE || ctx.isOptional(type);
    }
}
