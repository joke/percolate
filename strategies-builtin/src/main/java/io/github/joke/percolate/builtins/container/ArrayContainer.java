package io.github.joke.percolate.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ArrayTypeName;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.ParameterizedTypeName;
import io.github.joke.percolate.lib.javapoet.TypeName;
import io.github.joke.percolate.lib.javapoet.WildcardTypeName;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.code.Codegen;
import io.github.joke.percolate.spi.container.Sequence;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.Arrays;
import java.util.Optional;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.builtins.container.StreamContainer.STREAM;

// The sequence of an array. It has no declaration.
@AutoService(Extension.class)
@NoArgsConstructor
public final class ArrayContainer implements Sequence {

    @Override
    public String typeName() {
        return ARRAY;
    }

    @Override
    public String intermediate() {
        return STREAM;
    }

    @Override
    public Codegen open() {
        return code -> CodeBlock.of("$T.stream($L)", Arrays.class, code.value());
    }

    @Override
    public Optional<Codegen> close(final String intermediate, final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(intermediate)
                .filter(STREAM::equals)
                .map(name -> code -> toArray(code.value(), target.argument(0), ctx));
    }

    @VisibleForTesting
    CodeBlock toArray(final CodeBlock elements, final TypeUse component, final ResolveCtx ctx) {
        final var creatable = creatable(component, ctx);
        return typed(CodeBlock.of("$L$Z.toArray($T[]::new)", elements, creatable), component, creatable);
    }

    @Override
    public Codegen wrap(final TypeUse target, final ResolveCtx ctx) {
        return code -> single(code.value(), target.argument(0), ctx);
    }

    @VisibleForTesting
    CodeBlock single(final CodeBlock value, final TypeUse element, final ResolveCtx ctx) {
        final var creatable = creatable(element, ctx);
        return typed(CodeBlock.of("new $T[] {$L}", creatable, value), element, creatable);
    }

    @Override
    public Optional<Codegen> copy(final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(code -> CodeBlock.of("$L$Z.clone()", code.value()));
    }

    @VisibleForTesting
    TypeName creatable(final TypeUse use, final ResolveCtx ctx) {
        if (ctx.isArray(use)) {
            return ArrayTypeName.of(creatable(use.argument(0), ctx));
        }
        final var erasure = TypeName.get(ctx.erasure(use).getType());
        if (use.getArguments().isEmpty()) {
            return erasure;
        }
        final var unbounded = use.getArguments().stream()
                .map(argument -> WildcardTypeName.subtypeOf(Object.class))
                .toArray(TypeName[]::new);
        return ParameterizedTypeName.get((ClassName) erasure, unbounded);
    }

    // The array of creatable as the array of component. This cast is unchecked, and Java has no other way.
    @VisibleForTesting
    CodeBlock typed(final CodeBlock array, final TypeUse component, final TypeName creatable) {
        final var wanted = TypeName.get(component.getType());
        return creatable.equals(wanted) ? array : CodeBlock.of("($T) $L", ArrayTypeName.of(wanted), array);
    }
}
