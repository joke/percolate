package io.github.joke.percolate.spi.builtins.container;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.lib.javapoet.ArrayTypeName;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.ParameterizedTypeName;
import io.github.joke.percolate.lib.javapoet.TypeName;
import io.github.joke.percolate.lib.javapoet.WildcardTypeName;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Sequence;
import io.github.joke.percolate.spi.TypeUse;
import java.util.Arrays;
import java.util.Optional;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.builtins.container.StreamContainer.STREAM;

// The sequence of an array. It has no declaration.
@AutoService(Extension.class)
@NoArgsConstructor
public final class ArrayContainer implements Sequence {

    @Override
    public boolean matches(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.isArray(type);
    }

    @Override
    public Optional<TypeElement> erasure(final ResolveCtx ctx) {
        return Optional.empty();
    }

    @Override
    public String intermediate() {
        return STREAM;
    }

    @Override
    public CodeBlock open(final CodeBlock sequence) {
        return CodeBlock.of("$T.stream($L)", Arrays.class, sequence);
    }

    @Override
    public Optional<CodeBlock> close(
            final String intermediate, final CodeBlock elements, final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(intermediate).filter(STREAM::equals).map(name -> toArray(elements, target.argument(0), ctx));
    }

    @VisibleForTesting
    CodeBlock toArray(final CodeBlock elements, final TypeUse component, final ResolveCtx ctx) {
        final var creatable = creatable(component, ctx);
        return typed(CodeBlock.of("$L$Z.toArray($T[]::new)", elements, creatable), component, creatable);
    }

    @Override
    public CodeBlock wrap(final CodeBlock value, final TypeUse target, final ResolveCtx ctx) {
        final var element = target.argument(0);
        final var creatable = creatable(element, ctx);
        return typed(CodeBlock.of("new $T[] {$L}", creatable, value), element, creatable);
    }

    @Override
    public Optional<CodeBlock> copy(final CodeBlock sequence, final TypeUse target, final ResolveCtx ctx) {
        return Optional.of(CodeBlock.of("$L$Z.clone()", sequence));
    }

    // Java creates no array of a type with type arguments. It does create one with '?' for each argument.
    @VisibleForTesting
    TypeName creatable(final TypeUse use, final ResolveCtx ctx) {
        if (ctx.isArray(use.getType())) {
            return ArrayTypeName.of(creatable(use.argument(0), ctx));
        }
        final var erasure = TypeName.get(ctx.erasure(use.getType()));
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
