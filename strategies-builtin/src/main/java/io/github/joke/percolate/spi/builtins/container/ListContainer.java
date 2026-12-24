package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.spi.ExpansionStrategy;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.SourceProjection;
import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.stream.Collectors;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

// The java.util.List sequence container: candidacy + stream codegen in one class.
@AutoService({ExpansionStrategy.class, SourceProjection.class})
@NoArgsConstructor
public final class ListContainer extends CollectionContainer {

    @Override
    @VisibleForTesting
    protected boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isList(type);
    }

    @Override
    @VisibleForTesting
    protected TypeUse element(final TypeUse type, final ResolveCtx ctx) {
        return type.argument(0);
    }

    @Override
    @VisibleForTesting
    protected CodeBlock collector() {
        return CodeBlock.of("$T.toList()", Collectors.class);
    }

    @Override
    @VisibleForTesting
    protected Class<?> factoryType() {
        return List.class;
    }
}
