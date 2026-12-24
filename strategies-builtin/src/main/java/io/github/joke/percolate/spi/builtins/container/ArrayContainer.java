package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.SourceProjection;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Arrays;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.TypeUse.nonNull;

// The array sequence container. Opens via Arrays.stream; closes via toArray(…) with the constructor of the target.
// Arrays have no synchronous
// single-element wrap, so .wrap() stays empty (inherited default) — kind stays a sequence because .collect() is
// supplied. An array has no declared erasure (.kindErasure is empty); its kind is formed by .containerOf as a
// reflective array type.
@AutoService({ExpansionStrategy.class, SourceProjection.class})
@NoArgsConstructor
public final class ArrayContainer extends StreamContainer {

    @Override
    @VisibleForTesting
    protected boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isArray(type);
    }

    @Override
    @VisibleForTesting
    protected TypeUse element(final TypeUse type, final ResolveCtx ctx) {
        return type.argument(0);
    }

    @Override
    @VisibleForTesting
    protected Optional<TypeElement> kindErasure(final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    @VisibleForTesting
    protected Optional<TypeUse> containerOf(final TypeUse element, final ResolveCtx ctx) {
        return Optional.of(nonNull(ctx.arrayType(element.getType()), element));
    }

    @Override
    public Optional<UnarySnippet> iterate() {
        return Optional.of(container -> CodeBlock.of("$T.stream($L)", Arrays.class, container));
    }

    @Override
    public Optional<UnarySnippet> collect(final TypeUse target, final ResolveCtx ctx) {
        // Java makes no array of a type with type arguments, so the constructor uses the erasure.
        final var component = ctx.erasure(element(target, ctx).getType());
        return Optional.of(stream -> CodeBlock.of("$L$Z.toArray($T[]::new)", stream, component));
    }
}
